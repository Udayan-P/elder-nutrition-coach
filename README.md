# Elder Nutrition Coach

An Android app that helps older adults eat well: senior-friendly recipes, a grocery list, a daily nutrition tip with notifications, and an AI chat coach.

- **Android client:** Kotlin, Material Components, Retrofit, fragments with Navigation
- **Backend:** Python, FastAPI, OpenAI API (gpt-4o-mini)
- **AI safety guardrails:** checks run before the model is called. Medication and dosing questions are refused, urgent symptoms are sent to emergency care, self-harm or eating-disorder risk gets crisis guidance, and the user must accept a disclaimer first
- **Grounded answers:** a checked knowledge base answers common questions before the LLM is used; prompts include the user's allergies; low temperature and token caps keep replies short and safe
- **Rate limiting and input validation** on the API

---


This project has two parts:
- Android app (client)
- FastAPI backend (server)

Follow the steps below to run everything from a fresh unzip.

## Prerequisites

- Android Studio (latest stable)
- JDK 17
- Python 3.10+ (3.11 recommended)
- Android emulator or a physical Android device

## Folder structure (after unzip)

- app/                 Android client
- backend/             FastAPI backend
- build.gradle         Gradle root
- settings.gradle

## 1) Start the backend

From the project root:

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r backend/requirements.txt
```

Set your OpenAI API key (required):

```bash
export OPENAI_API_KEY="YOUR_KEY_HERE"
```

Optional backend settings:

```bash
export OPENAI_MODEL="gpt-4o-mini"
export OPENAI_TEMPERATURE="0.2"
export OPENAI_MAX_OUTPUT_TOKENS="350"
```

Run the server:

```bash
uvicorn backend.main:app --reload --host 0.0.0.0 --port 8000
```

You should see:
- http://127.0.0.1:8000/ returns a JSON health response

## 2) Run the Android app

Open the project folder in Android Studio.

1. Let Gradle sync finish.
2. Start an Android emulator (or plug in a device).
3. Click Run.

The app expects the backend at:

```
http://10.0.2.2:8000/
```

That URL maps the Android emulator to your host machine. If you use a physical device, update:

```
app/src/main/java/com/example/eldersnutritioncoach/network/NetworkModule.kt
```

Replace BASE_URL with your machine IP, for example:

```
http://192.168.1.50:8000/
```

## 3) Common issues

- "Failed to connect": confirm the backend is running and BASE_URL matches your setup.
- Physical device cannot reach host: use your host IP or run `adb reverse tcp:8000 tcp:8000`.
- Notifications not showing: enable notification permission in Android settings.

## 4) Quick test flow

1. Launch the app and complete onboarding.
2. Open Recipes and load the list.
3. Open Daily Tip and tap "Next tip".
4. Open Chat and send a question.

If those work, the app and backend are connected correctly.
