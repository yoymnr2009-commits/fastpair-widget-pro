# מדריך קצר: העלאה ל-GitHub, 4 מפתחות חתימה ובניית APK

## שלב 1: יצירת מאגר חדש ב-GitHub והעלאת הקבצים
1. היכנס ל-GitHub → לחץ **New repository** (למשל `fastpair-widget-pro`).
2. פתח את ה-ZIP שקיבלת והעלה את **כל** הקבצים והתיקיות שבו לשורש המאגר (חשוב שגם תיקיית `.github/workflows` תעלה).

## שלב 2: בנייה ראשונה מיידית (בלי מפתחות)
ברגע שהעלית את הקבצים לענף `main`:
1. היכנס ללשונית **Actions** במאגר.
2. פתח את ההרצה של **Build Debug APK (No Secrets Required)**.
3. בסיום (כ-2 דקות), גלול ל-**Artifacts** והורד את `FastPairWidget-Pro-debug`.

## שלב 3: הוספת 4 מפתחות החתימה (לעדכונים חלקים על גבי אותה אפליקציה)
הרץ פעם אחת בלבד במחשב שלך (Windows PowerShell / Mac / Linux) את הפקודה:

```bash
keytool -genkeypair -v -keystore pro-release.jks -alias fastpairpro -keyalg RSA -keysize 2048 -validity 10000
```

אחר כך המר את הקובץ ל-Base64:
- **Mac / Linux**: `base64 -w 0 pro-release.jks`
- **Windows PowerShell**: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("pro-release.jks")) | clip`

כעת ב-GitHub היכנס ל-**Settings → Secrets and variables → Actions → New repository secret** והוסף בדיוק 4 Secrets:
1. `ANDROID_KEYSTORE_BASE64` — מחרוזת ה-Base64 שהעתקת
2. `ANDROID_KEYSTORE_PASSWORD` — הסיסמה שבחרת ל-keystore
3. `ANDROID_KEY_ALIAS` — השם שנתת (`fastpairpro`)
4. `ANDROID_KEY_PASSWORD` — סיסמת המפתח (לרוב זהה לסיסמת ה-keystore)

> **שמור עותק גיבוי של `pro-release.jks` והסיסמה!** כל עוד תחתום באותו מפתח ותשמור על `applicationId = "com.yohanan.fastpairwidget.pro"`, כל עדכון יותקן ישירות מעל האפליקציה הקיימת בלי לאבד הגדרות או ווידג'ט.

## שלב 4: הפעלת עדכונים מתוך האפליקציה
פתח את הקובץ `app/src/main/java/com/yohanan/fastpairwidget/AppUpdater.kt` והחלף את השורה:
```kotlin
private const val GITHUB_REPO = "YOUR_GITHUB_USERNAME/YOUR_REPO_NAME"
```
בשם המאגר האמיתי שלך (למשל `"yoymnr2009-commits/fastpair-widget-pro"`).

כשאתה רוצה לשחרר גרסה חדשה: העלה את `versionCode` ו-`versionName` ב-`app/build.gradle.kts`, ולחץ ב-**Actions → Build Signed Release APK & GitHub Release → Run workflow**.
