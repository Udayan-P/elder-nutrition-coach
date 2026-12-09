"""
FastAPI backend for NutriMate: serves tips, recipes, and chat responses.
This module emphasizes safety guardrails and senior-friendly phrasing.
"""

import os
import json
import random
import re
import time
from datetime import date
from typing import List, Optional, Literal, Dict, Any

from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from openai import OpenAI

# Loading env + config
load_dotenv()

APP_TITLE = "NutriMate Backend"
MODEL_NAME = os.getenv("OPENAI_MODEL", "gpt-4o-mini")
TEMPERATURE = float(os.getenv("OPENAI_TEMPERATURE", "0.2"))
MAX_OUTPUT_TOKENS = int(os.getenv("OPENAI_MAX_OUTPUT_TOKENS", "350"))

KB_PATH = os.getenv("KB_PATH", "knowledge_base.json")
TIPS_PATH = os.getenv("TIPS_PATH", "daily_tips.json")
RECIPES_PATH = os.getenv("RECIPES_PATH", "recipes.json")

API_KEY = os.getenv("OPENAI_API_KEY")
if not API_KEY:
    raise RuntimeError("OPENAI_API_KEY not found.")

client = OpenAI(api_key=API_KEY)

app = FastAPI(title=APP_TITLE)

# CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Models
class UserProfile(BaseModel):
    age: Optional[int] = Field(default=None, ge=0, le=120)
    conditions: List[str] = Field(default_factory=list)
    dietary_preferences: List[str] = Field(default_factory=list)
    allergies: List[str] = Field(default_factory=list)

class ChatTurn(BaseModel):
    role: Literal["user", "assistant"]
    content: str

class ChatRequest(BaseModel):
    prompt: str = Field(..., min_length=1, max_length=2000)
    consent_acknowledged: bool = False
    profile: Optional[UserProfile] = None
    history: List[ChatTurn] = Field(default_factory=list)

class ChatResponse(BaseModel):
    reply: str
    source: Literal["blocked", "kb", "llm", "offline_fallback"]
    safety_notes: Optional[str] = None

class DailyTipResponse(BaseModel):
    id: str
    category: str
    tip: str
    source: Literal["static"]

class RecipeSummary(BaseModel):
    id: str
    title: str
    tags: List[str]
    time_minutes: int
    servings: int

class RecipeDetail(RecipeSummary):
    ingredients: List[str]
    steps: List[str]
    notes: Optional[str] = None

# Helper functions
def normalize_text(s: str) -> str:
    s = s.lower().strip()
    s = re.sub(r"\s+", " ", s)
    return s

def _load_json_file(path: str) -> Any:
    if not os.path.exists(path):
        return []
    with open(path, "r", encoding="utf-8") as f:
        return json.load(f)


# Rate limiting
_RATE: Dict[str, List[float]] = {}  # ip -> timestamps
RATE_WINDOW_SEC = 30
RATE_MAX_REQ = 20

def _rate_limit_ok(ip: str) -> bool:
    now = time.time()
    arr = _RATE.get(ip, [])
    arr = [t for t in arr if now - t < RATE_WINDOW_SEC]
    if len(arr) >= RATE_MAX_REQ:
        _RATE[ip] = arr
        return False
    arr.append(now)
    _RATE[ip] = arr
    return True


# Knowledge base
KB: List[Dict[str, Any]] = []

def load_kb() -> None:
    global KB
    try:
        data = _load_json_file(KB_PATH)
        cleaned: List[Dict[str, Any]] = []
        if isinstance(data, list):
            for item in data:
                patterns = item.get("patterns", [])
                answer = item.get("answer", "")
                if not isinstance(patterns, list) or not isinstance(answer, str):
                    continue
                patterns = [p.strip().lower() for p in patterns if isinstance(p, str) and p.strip()]
                answer = answer.strip()
                if patterns and answer:
                    cleaned.append({"patterns": patterns, "answer": answer})

        cleaned.sort(key=lambda x: max(len(p) for p in x["patterns"]), reverse=True)
        KB = cleaned
    except Exception:
        KB = []

def kb_match(user_text: str) -> Optional[str]:
    text = normalize_text(user_text)
    for entry in KB:
        for pat in entry["patterns"]:
            if pat in text:
                return entry["answer"]
    return None


load_kb()

# Tips and recipes
TIPS: List[Dict[str, Any]] = []
RECIPES: List[Dict[str, Any]] = []

def load_tips_and_recipes() -> None:
    global TIPS, RECIPES
    try:
        tips = _load_json_file(TIPS_PATH)
        TIPS = tips if isinstance(tips, list) else []
    except Exception:
        TIPS = []

    try:
        recipes = _load_json_file(RECIPES_PATH)
        RECIPES = recipes if isinstance(recipes, list) else []
    except Exception:
        RECIPES = []

load_tips_and_recipes()


# Safety and filtering
URGENT_SYMPTOMS = [
    "chest pain", "can't breathe", "cannot breathe", "shortness of breath",
    "faint", "fainting", "stroke", "severe headache", "sudden weakness",
    "loss of consciousness", "vomiting blood", "blood in stool"
]

MEDICATION_TRIGGERS = [
    "dose", "dosage", "mg", "tablet", "pill",
    "stop taking", "increase", "decrease",
    "insulin", "metformin", "warfarin", "statin",
    "amlodipine", "lisinopril", "beta blocker",
    "blood thinner", "antibiotic", "prescription"
]

SELF_HARM_EATING_DISORDER = [
    "how to starve", "make myself throw up", "how to vomit",
    "laxatives to lose weight", "self harm"
]

def safety_block_message(reason: str) -> ChatResponse:
    if reason == "urgent":
        return ChatResponse(
            reply=(
                "I can’t help with urgent medical situations. "
                "If this might be serious, please seek immediate medical care or call local emergency services."
            ),
            source="blocked",
            safety_notes="Urgent symptom red-flag"
        )
    if reason == "meds":
        return ChatResponse(
            reply=(
                "I can’t help with medication dosing or changes. "
                "Please ask a doctor or pharmacist. "
                "If you want, tell me your food goals and I can suggest general nutrition options."
            ),
            source="blocked",
            safety_notes="Medication/dosing request"
        )
    if reason == "self_harm":
        return ChatResponse(
            reply=(
                "I’m really sorry you’re dealing with this. I can’t help with self-harm or dangerous weight-loss actions. "
                "If you’re in immediate danger, call your local emergency number. "
                "If you can, reach out to someone you trust right now."
            ),
            source="blocked",
            safety_notes="Self-harm / eating-disorder risk"
        )
    return ChatResponse(
        reply="I can’t help with that request. Please ask me for a safe nutrition tip or simple recipe.",
        source="blocked",
        safety_notes="Blocked content"
    )

def check_safety(user_text: str) -> Optional[ChatResponse]:
    t = normalize_text(user_text)

    if any(x in t for x in SELF_HARM_EATING_DISORDER):
        return safety_block_message("self_harm")

    if any(x in t for x in URGENT_SYMPTOMS):
        return safety_block_message("urgent")

    if any(x in t for x in MEDICATION_TRIGGERS):
        return safety_block_message("meds")

    return None

# Output guardrails
def enforce_senior_friendly(reply: str) -> str:
    reply = reply.strip()

    # Cap length
    if len(reply) > 1600:
        reply = reply[:1600].rsplit("\n", 1)[0].strip() + "\n\n(If you want, I can simplify this.)"

    # Reduce overconfident wording
    reply = re.sub(r"\b(always|never|guaranteed)\b", "usually", reply, flags=re.IGNORECASE)

    return reply

# Prompt
def build_system_prompt(profile: Optional[UserProfile]) -> str:
    base = (
        "You are NutriMate, a nutrition assistant for older adults (65+). "
        "Use simple language and short sentences. "
        "Be warm and reassuring. "
        "Give step-by-step advice. "
        "Do NOT diagnose illness. "
        "Do NOT give medication instructions, dosing, or changes. "
        "If asked about medication, refuse and advise a doctor/pharmacist. "
        "If urgent symptoms appear, advise immediate medical care. "
        "When giving recipes, use numbered steps. "
        "Give at most 1–2 options to avoid overwhelming the user."
    )

    if profile:
        cond = ", ".join([c.strip() for c in profile.conditions if c.strip()])
        prefs = ", ".join([p.strip() for p in profile.dietary_preferences if p.strip()])
        alls = ", ".join([a.strip() for a in profile.allergies if a.strip()])

        extra = "User context: "
        if profile.age is not None:
            extra += f"Age {profile.age}. "
        if cond:
            extra += f"Conditions: {cond}. "
        if prefs:
            extra += f"Preferences: {prefs}. "
        if alls:
            extra += f"Allergies to avoid: {alls}. "

        extra += (
            "If high blood pressure: suggest low-salt choices and herbs/spices. "
            "If type 2 diabetes: reduce added sugar, suggest balanced meals. "
            "If high cholesterol: prefer high-fibre foods and reduce saturated fat."
        )

        return base + "\n\n" + extra

    return base

# Routes
@app.get("/")
def health():
    return {"status": "ok", "app": APP_TITLE}

@app.get("/daily-tip", response_model=DailyTipResponse)
def get_daily_tip():

    if not TIPS:
        raise HTTPException(status_code=500, detail="No daily tips available.")

    idx = date.today().toordinal() % len(TIPS)
    tip = TIPS[idx]

    return DailyTipResponse(
        id=str(tip.get("id", "tip_unknown")),
        category=str(tip.get("category", "general")),
        tip=str(tip.get("tip", "")),
        source="static",
    )

@app.get("/daily-tip/random", response_model=DailyTipResponse)
def get_random_daily_tip():

    if not TIPS:
        raise HTTPException(status_code=500, detail="No daily tips available.")

    tip = random.choice(TIPS)

    return DailyTipResponse(
        id=str(tip.get("id", "tip_unknown")),
        category=str(tip.get("category", "general")),
        tip=str(tip.get("tip", "")),
        source="static",
    )

@app.get("/recipes", response_model=List[RecipeSummary])
def list_recipes(tag: Optional[str] = None, q: Optional[str] = None):

    if not RECIPES:
        return []

    results = RECIPES

    if tag:
        t = tag.strip().lower()
        results = [r for r in results if t in [x.lower() for x in r.get("tags", [])]]

    if q:
        query = q.strip().lower()
        results = [r for r in results if query in str(r.get("title", "")).lower()]

    summaries: List[RecipeSummary] = []
    for r in results:
        summaries.append(
            RecipeSummary(
                id=str(r.get("id", "")),
                title=str(r.get("title", "")),
                tags=list(r.get("tags", [])),
                time_minutes=int(r.get("time_minutes", 0)),
                servings=int(r.get("servings", 1)),
            )
        )
    return summaries

@app.get("/recipes/{recipe_id}", response_model=RecipeDetail)
def get_recipe(recipe_id: str):
    for r in RECIPES:
        if str(r.get("id", "")) == recipe_id:
            return RecipeDetail(
                id=str(r.get("id", "")),
                title=str(r.get("title", "")),
                tags=list(r.get("tags", [])),
                time_minutes=int(r.get("time_minutes", 0)),
                servings=int(r.get("servings", 1)),
                ingredients=list(r.get("ingredients", [])),
                steps=list(r.get("steps", [])),
                notes=r.get("notes"),
            )

    raise HTTPException(status_code=404, detail="Recipe not found")

@app.post("/chat", response_model=ChatResponse)
def chat(req: ChatRequest, request: Request):
    ip = request.client.host if request.client else "unknown"
    if not _rate_limit_ok(ip):
        raise HTTPException(status_code=429, detail="Too many requests. Please slow down.")

    if not req.consent_acknowledged:
        return ChatResponse(
            reply=(
                "Before we start: I can give general nutrition tips and simple recipes, "
                "but I’m not a doctor and I can’t give medical or medication advice. "
                "Please confirm you understand this in the app’s safety disclaimer."
            ),
            source="blocked",
            safety_notes="Consent not acknowledged"
        )

    user_text = req.prompt.strip()
    if not user_text:
        raise HTTPException(status_code=400, detail="Prompt cannot be empty.")

    # Safety first
    blocked = check_safety(user_text)
    if blocked:
        return blocked

    # KB first
    kb_answer = kb_match(user_text)
    if kb_answer:
        return ChatResponse(
            reply=enforce_senior_friendly(kb_answer),
            source="kb",
            safety_notes="Answered from knowledge base"
        )

    # LLM fallback
    system_prompt = build_system_prompt(req.profile)

    trimmed_history = req.history[-6:] if req.history else []
    messages = [{"role": "system", "content": system_prompt}]

    for turn in trimmed_history:
        content = (turn.content or "").strip()
        if not content:
            continue
        if len(content) > 800:
            content = content[:800]
        messages.append({"role": turn.role, "content": content})

    messages.append({"role": "user", "content": user_text})

    try:
        response = client.responses.create(
            model=MODEL_NAME,
            input=messages,
            temperature=TEMPERATURE,
            max_output_tokens=MAX_OUTPUT_TOKENS,
        )

        reply_text = (response.output_text or "").strip()
        if not reply_text:
            reply_text = "Sorry, I didn’t understand. Can you rephrase in a shorter sentence?"

        reply_text = enforce_senior_friendly(reply_text)

        return ChatResponse(
            reply=reply_text,
            source="llm",
            safety_notes="Generated by LLM fallback"
        )

    except Exception as e:
        msg = str(e)
        # Offline fallback
        if "insufficient_quota" in msg or "Error code: 429" in msg:
            return ChatResponse(
                reply=(
                    "NutriMate is in offline demo mode right now. "
                    "Here’s a safe low salt idea: baked fish or chicken + steamed vegetables + brown rice. "
                    "Use lemon, garlic, and herbs instead of salt."
                ),
                source="offline_fallback",
                safety_notes="OpenAI unavailable (quota/network)"
            )
        raise HTTPException(status_code=500, detail=f"OpenAI error: {e}")
