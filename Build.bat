@echo off
chcp 65001 >nul
echo ========================================
echo  ميدو - بناء نسخة التطوير (المرحلة 1)
echo ========================================
if not exist "local.properties" (
  echo [تنبيه] ملف local.properties مش موجود.
  echo افتح المشروع في Android Studio أول مرة عشان يتولد تلقائي،
  echo أو أنشئه يدويًا وفيه سطر واحد:
  echo sdk.dir=C:\Users\%USERNAME%\AppData\Local\Android\Sdk
  pause
  exit /b 1
)
call gradlew.bat assembleDebug
if %ERRORLEVEL% neq 0 (
  echo [خطأ] البناء فشل — راجع رسائل الخطأ فوق.
  pause
  exit /b 1
)
echo [تمام] الـ APK جاهز: app\build\outputs\apk\debug\app-debug.apk
echo للتثبيت على التليفون: adb install -r app\build\outputs\apk\debug\app-debug.apk
pause
