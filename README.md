# OfflineAI (private, offline)

## Setup
1. Android Studio mein `File > Open` karke is folder ko kholo. Gradle sync hone do.
2. Model download karo (Hugging Face / Kaggle se) — `gemma3-1b-it-int4.task` (ya MediaPipe format ka koi bhi `.task` LLM).
3. Phone mein USB debugging on karke PC se push karo:
   adb push gemma3-1b-it-int4.task /sdcard/Android/data/com.example.offlineai/files/model.task
   (ya file manager se wahi path banakar copy karo)
4. App build karke install karo (Run ▶).

## Notes
- Phone par RAM kam hai: 1B model hi use karo.
- Pehli baar load hone mein 10–30 sec lag sakte hain. Reply dheere aayega, ye normal hai.
- INTERNET permission nahi hai, isliye app network use nahi karta.
