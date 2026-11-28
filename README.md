# 🤖 ميدو — Mido

### وكيل ذكاء اصطناعي ساكن على تليفونك — مش مخ سحابي
### An on-device AI agent that lives on your phone — not in the cloud

> **ميدو** بيفهم أوامرك بالعربي (وبالإنجليزي)، وبينفذها على جهازك نفسه — من غير ما أي بيانات تطلع من تليفونك.
> **Mido** understands your commands in Arabic (and English) and carries them out on your own device — no data ever leaves your phone.

![Main screen](docs/images/main-screen.webp)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-9%2B-green.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-100%25-purple.svg)](https://kotlinlang.org)
[![llama.cpp](https://img.shields.io/badge/Brain-llama.cpp%20%2B%20Qwen2.5-blue.svg)](https://github.com/ggml-org/llama.cpp)
[![Build](https://github.com/shekomorad991/mido-agent/actions/workflows/android.yml/badge.svg)](https://github.com/shekomorad991/mido-agent/actions)

**🌐 اللغة / Language:** العربية أولًا في هذا الملف، ثم English below — [English version](#-english).

---

## 🇪🇬 العربية

## 📖 ما هو ميدو؟

**ميدو** وكيل ذكاء اصطناعي شخصي يعيش على هاتفك الأندرويد. ليس تطبيق مهام جاهزة ولا مساعدًا سحابيًا — بل **عقل صغير محلي** (نموذج لغوي يعمل على الجهاز نفسه) يفهم أوامرك الحرة بالعربية المصرية، ويحوّلها إلى أفعال حقيقية: يفتح التطبيقات، يقرأ رسائلك، ينظّف الملفات المؤقتة، يصوّر ويبعت، ويتعلّم منك روتينات جديدة — **كل ده على الجهاز، من غير سحابة، ومن غير ما بياناتك تخرج من تليفونك.**

وُلد المشروع على هاتف **Samsung Galaxy M30s (أندرويد 9، 4 جيجا رام)** — جهاز قديم ومتواضع، عمدًا: لو اشتغل هنا، يشتغل في أي مكان. 💪

### 🎯 الفكرة في سطر

> **أنت بتوصف اللي عايزه بالكلام — ميدو بيفهمه، وينفذه، ولو عايز يعمل حاجة جديدة بيتعلمها منك.**

### ✨ المبادئ اللي بتحكم ميدو

| المبدأ | معناه |
|---|---|
| 🏠 **ساكن التليفون** | التنفيذ والذاكرة والتحكم كلها على الجهاز. مفيش سحابة. |
| 🪶 **صغير وخفيف** | أقل استهلاك ممكن للبطارية والذاكرة. مفيش شغل تقيل في الخلفية. |
| 🤫 **هادي** | بيتكلم بس لما يكون عنده حاجة يبلغها. مفيش رغي ولا إشعارات من غير سبب. |
| 🇪🇬 **بيتكلم مصري** | كل نصوص الواجهة والتقارير بالعربية المصرية. |
| ✅ **بيبلغ باختصار** | تقرير الإنجاز القياسي: «خلصت» + سطر ملخص واحد — مش أكتر. |
| 🔒 **مفيش حاجة من ورا ضهرك** | كل إجراء بيتسجل في السجل (وقته وخطواته ونتيجته)، والإشعار الثابت ظاهر دايمًا. |
| 🛡️ **الأمان أولًا** | أي إجراء لا رجعة فيه (إرسال، حذف، دفع، نشر) محتاج موافقتك — دايمًا. |

---

## 🚀 المميزات

### ✅ شغالة دلوقتي

- 🧠 **مخ محلي حقيقي** — نموذج Qwen2.5-1.5B يعمل عبر llama.cpp على الجهاز نفسه (4.3 كلمة/ثانية بخيطين، **6.8 كلمة/ثانية بـ 4 خيوط** على الـ M30s).
- 💬 **فهم الأوامر الحرة** — مش كلمات مفتاحية بس: «وريلي الرسايل اللي وصلتني»، «شوفلي الايميلات»، «افتح الجيميل» — كلها بتتفتح صح.
- 📧 **قراية الإيميل وتلخيصه** — «افتح أول رسالة في الجيميل وقولي بتتكلم عن إيه» → بيفتح أول رسالة ويقراها ويلخّصها في جملتين بالمصري.
- 📬 **فتح الجيميل** — بيفتح Gmail ويتأكد إنه على صندوق الوارد قبل ما يقول «خلصت».
- 🧹 **تنظيف الملفات المؤقتة** — من **قايمة بيضاء** أنت اللي بتملاها؛ القايمة بتبدأ فاضية فمش بيمسح أي حاجة من غير إذنك.
- 📊 **قياس أداء المخ** — شاشة Benchmark مدمجة تقيس سرعة النموذج والذاكرة والحرارة على جهازك.
- ⚡ **موجه سريع قبل المخ** — الأوامر المعروفة بتتنفذ فورًا (< ثانية) من غير ما تشغّل النموذج.

### 🔨 تحت البناء

- 🎓 **وضع التعلّم (Training Mode)** — سجّل خطواتك مرة واحدة، ميدو يعرض اللي فهمه للتصحيح والموافقة، وبعدها الروتين يبقى جاهز للتنفيذ.
- 🗣️ **باني الروتينات بالكلام (الهدف الأصلي للتطبيق)** — توصّف الخطوات بالعربي، المخ يرتّبها كخطوات، يعرضها عليك للتصحيح والموافقة، يحفظها كروتين، وينفذها تحت إشرافك.
- 📸 **روتين الكاميرا + واتساب** — يصوّر 3 صور ويبعتها لصديق بالكلام اللي تحدده.
- 🌅 **تقرير الصباح** — ملخص يومك أول ما تصحى.
- 💬 **مساعدة برمجية** — ترجمة أوامر برمجية (كلام عادي ← كود)، وشرح كود، والمساعدة في الأعطال المفاجئة.
- 📚 **كتالوج 50+ روتين يومي** — روتينات جاهزة لأكتر حاجات الإنسان بيحتاجها على تليفونه (قريبًا في نسخة الإصدار).

### 🔮 بعد كده

- 🔗 **قناة تصعيد اختيارية** — لما المهمة تحتاج تفكير أصعب، ميدو يسأل مستشار خارجي (اختياري، ومقفول افتراضيًا).
- 🐦 **ردود X/Twitter** — مسودات للمراجعة أولًا، وبعدها رد تلقائي حسب نوع الموقف.
- 👀 **وضع المراقبة والتعلّم في الخلفية** — يلاحظ معلومات تقنية جديدة ويسألك قبل ما يحفظ أو يطبّق أي حاجة.

---

## 📸 صور من التطبيق

| الشاشة الرئيسية | تنفيذ مهمة |
|---|---|
| ![Main screen](docs/images/main-screen.webp) | ![Executing task](docs/images/executing-task.webp) |

| وضع التعلّم | التصعيد |
|---|---|
| ![Training mode](docs/images/training-mode.webp) | ![Escalation](docs/images/escalation.webp) |

> الصور دي نماذج تصميم (mockups) للواجهة — الشاشة الرئيسية الحقيقية شغالة على الجهاز بنفس الشكل والثيم الداكن.

---

## 🧠 اختيار موديل المخ حسب جهازك

ميدو بيشتغل بأي نموذج GGUF متوافق مع llama.cpp. النموذج **مش مدمج في التطبيق** — بتنزّله مرة واحدة على جهازك (مجلد Downloads) وبتختاره من الإعدادات.

| النموذج | الحجم | الرام المطلوبة | السرعة المتوقعة | مناسب لـ |
|---|---|---|---|---|
| **Qwen2.5-0.5B-Instruct Q4_K_M** | ~350 ميجا | ~600 ميجا | أسرع | 📱 أجهزة 2–3 جيجا رام، أندرويد 9–10 |
| **Qwen2.5-1.5B-Instruct Q4_K_M** ⭐ | ~986 ميجا | ~1.2 جيجا | 4–7 كلمة/ث | ✅ **الافتراضي — مُختبَر على Galaxy M30s (4 جيجا رام، أندرويد 9): 6.8 كلمة/ث بـ 4 خيوط** |
| Qwen2.5-3B-Instruct Q4_K_M | ~1.9 جيجا | ~2.4 جيجا | أبطأ | أجهزة 6+ جيجا رام (غير مُختبَر بعد) |

**القاعدة:** لو جهازك 4 جيجا رام أو أكتر → 1.5B. لو 2–3 جيجا → 0.5B. النموذج الأصغر أسرع لكن فهمه أضعف — وجرّب بنفسك من شاشة قياس الأداء المدمجة قبل ما تثبّت اختيارك.

📥 **تحميل النماذج:** من [Hugging Face — bartowski/Qwen2.5-1.5B-Instruct-GGUF](https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF) (ملف `Qwen2.5-1.5B-Instruct-Q4_K_M.gguf`) — حط الملف في مجلد Downloads على تليفونك.

> ⚠️ **ملحوظة أندرويد 9:** التخزين المقيّد (Scoped Storage) مش مفروض على أندرويد 9، فميدو بيقرا ملف النموذج بمسار عادي من Downloads. على أندرويد 11+ استخدم منتقي الملفات من داخل التطبيق.

---

## 🛡️ حماية ملفات نظام الهاتف — بروت أو من غير روت

**ده وعد أساسي في المشروع، مش ميزة جانبية.**

ميدو **لا يمس ملفات النظام أبدًا** — سواء كان الجهاز بروت (rooted) أو من غير روت:

| الطبقة | الحماية |
|---|---|
| 🤖 **نظام أندرويد نفسه** | مجلدات `/system` و `/vendor` للقراءة فقط (read-only mounts). على الأجهزة العادية (من غير روت) أوامر `adb root` و `remount` بتفشل أصلًا. |
| 👤 **صلاحيات محدودة** | `adb shell` و Shizuku بيشتغلوا كمستخدم `shell` (uid 2000) — **مش روت**. Shizuku بيدي صلاحيات واجهات النظام بس، مش وصول خام لملفات النظام. |
| 🧹 **قايمة بيضاء للتنظيف** | روتين التنظيف بيمسح من مجلدات **أنت حددتها** وبس، والقايمة بتبدأ **فاضية**. مجلدات الصور والمستندات والتحميلات والواتساب محمية بالاسم — حتى لو كانت جوه مجلد cache. |
| 📁 **مسارات قانونية** | كل مسار بيتحل لـ canonical path قبل الحذف، مع حارس ضد روابط symlink اللي ممكن تهرب بره المجلد المسموح. |
| 🚫 **امتدادات محمية** | ملفات الصور والفيديو والصوت والمستندات والأرشيف وملفات APK **لا تُحذف أبدًا** — حتى لو كانت جوه مجلد cache. |
| 🐚 **أوامر شل مقيدة** | أوامر النظام المسموحة قايمة بيضاء صغيرة (زي إيقاف تطبيق باسمه) — مفيش شل خام مفتوح. |
| 🖥️ **من الكمبيوتر** | أي مستمع على الكمبيوتر بيعرض أفعال مسموحة بس — عمره ما يفتح شل خام على جهازك. |
| ✋ **موافقة على كل إجراء** | الإرسال والحذف والدفع والنشر — كلها محتاجة موافقتك الصريحة، إجراءً إجراءً. |

> **الخلاصة:** ميدو وكيل مساعد، مش أداة كسر حماية. لو جهازك بروت، ميدو **مش هيستخدم الروت** للمس ملفات النظام — القواعد دي ثابتة في الكود، مش في الإعدادات.

---

## 🔐 الخصوصية

- **100% محلي:** النموذج والذاكرة (Room) والتنفيذ كلها على جهازك. مفيش مزامنة سحابية.
- **مفيش بيانات بتخرج:** أوامرك ورسايلك وسجلاتك مش بتتبعت لأي سيرفر.
- **الإنترنت عبر الواي فاي بس:** بيانات الموبايل خارج النطاق — ميدو بيستخدم الواي فاي للبحث والتعلّم بس، وبإذنك.
- **التصعيد اختياري:** قناة الاستشارة الخارجية مقفولة افتراضيًا، وبتتفتح بإذنك الصريح بس.
- **مفيش كلمات سر ولا مفاتيح في الكود:** المشروع اتراجع قبل النشر العام — مفيش أي بيانات اعتماد في الكود أو في تاريخ Git.

---

## 📲 التثبيت

### من نسخة الإصدار (الأسهل)

1. نزّل آخر APK من صفحة [Releases](https://github.com/shekomorad991/mido-agent/releases).
2. ثبّتها على تليفونك (اسمح بالتثبيت من مصادر غير معروفة لمرة واحدة).
3. نزّل ملف النموذج (Qwen2.5-1.5B) وحطه في Downloads.
4. افتح ميدو → فعّل **خدمة الوصول** (الإعدادات ← إمكانية الوصول ← ميدو) → وافق على **استثناء البطارية**.
5. جرّب: اكتب «افتح الجيميل».

> ⚠️ **تحديث نسخة التطوير (debug):** كل بناء CI بيولّد مفتاح توقيع جديد، فالتثبيت فوق النسخة القديمة بيفشل — **احذف النسخة القديمة الأول وبعدين ثبّت الجديدة.** (نسخ الإصدار الموقعة بمفتاح ثابت مش محتاجة الخطوة دي.)

### البناء من المصدر

**المتطلبات:** Android Studio (Ladybug 2024.2+)، JDK 17، Android SDK 34، NDK r27c.

```bash
git clone https://github.com/shekomorad991/mido-agent.git
cd mido-agent/app
./gradlew assembleDebug
# الـ APK: app/build/outputs/apk/debug/app-debug.apk
```

أو على ويندوز: شغّل `Build.bat` من مجلد `app/`.

**أول تشغيل:**
1. فعّل **خدمة الوصول**: الإعدادات ← إمكانية الوصول ← «ميدو — التحكم في الشاشة» ← تشغيل.
2. **استثناء البطارية**: وافق على «تجاهل تحسين البطارية» عشان النظام ما يقتلوش.
3. **Shizuku** (اختياري، للعمليات المتقدمة): افتح تطبيق Shizuku ← Start ← «Start via ADB» (مرة بعد كل إعادة تشغيل).
   - ملحوظة: أندرويد 9 مفيهوش تصحيح لاسلكي (بيبدأ من أندرويد 11) — كل مرة بتحتاج كابل USB وكمبيوتر يشغّل `start.sh`.

### البناء التلقائي (CI)

كل Push على `main` بيبني نسختين عبر GitHub Actions (أوبونتو + ويندوز) — شوف [android.yml](.github/workflows/android.yml). نسخة ويندوز هي اللي بتتوزع للتجربة.

---

## 🏗️ البنية

```
app/
├── Build.bat                      ← بناء على ويندوز
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── docs/images/                   ← صور الواجهة المستخدمة في الملف ده
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── cpp/                   ← llama.cpp (بييجي وقت البناء من الوسم b12826) + llama_bridge.cpp
        └── java/com/sherif/localagent/
            ├── MainActivity.kt / MidoApp.kt
            ├── identity/MidoIdentity.kt   ← قواعد هوية ميدو
            ├── service/   ← خدمة الخمول + منفّذ المهام + حالة الوكيل
            ├── memory/    ← Room: الروتينات + الحقائق + الدروس + السجل
            ├── hands/     ← وصول + Shizuku + Camera2 + فتح التطبيقات
            ├── eyes/      ← قارئ شجرة الشاشة
            ├── brain/     ← المخ المحلي (LocalBrain + GBNF grammar) + موجّه الأوامر + code_helper
            ├── escalation/← هيكل التصعيد (المرحلة 3)
            ├── routines/  ← افتح الجيميل + اقرأ أول رسالة + التنظيف + أمر غير معروف
            └── ui/        ← الشاشة الرئيسية + شاشة قياس الأداء + ViewModel + الثيم
```

**ازاي ميدو بيفهم أمرك؟**
1. **الموجه أولًا** — الأوامر المعروفة (روتينات متعلمة) بتتنفذ فورًا من غير ما تشغّل النموذج.
2. **المخ ثانيًا** — الأوامر الحرة بتروح للنموذج المحلي، اللي بيطلع JSON منظم (`intent` + `slots`) عبر GBNF grammar — مش كلام حر.
3. **التنفيذ** — الروتين بيستخدم الإيدين (Accessibility + Intents + Shizuku) والعينين (شجرة الشاشة) عشان ينفذ، وبيتأكد من النتيجة على الشاشة قبل ما يقول «خلصت».

---

## 🗺️ خارطة الطريق

- [x] **المرحلة 1** — الأساس: خدمة خمول، Room، وصول، Shizuku، أول روتين (افتح الجيميل).
- [x] **المرحلة 2 (أ)** — المخ المحلي: llama.cpp + Qwen2.5-1.5B، قياس أداء (6.8 كلمة/ث بـ 4 خيوط)، فهم الأوامر الحرة، قراية الإيميل وتلخيصه.
- [ ] **المرحلة 2 (ب)** — باني الروتينات بالكلام + وضع التعلّم بالتسجيل + كتالوج 50+ روتين.
- [ ] **المرحلة 3** — التصعيد المنظم + حفظ الدروس + ردود X + وضع المراقبة.
- [ ] **الإصدار 1.0** — نسخة مستقرة موقعة + دليل داخل التطبيق + اختيار الموديل حسب الجهاز.

---

## 🤝 المساهمة

المساهمات مرحب بيها! اقرأ [CONTRIBUTING.md](CONTRIBUTING.md) لو موجود، أو ببساطة:

1. اعمل Fork للمشروع.
2. اعمل فرع جديد لميزتك (`git checkout -b feature/amazing-feature`).
3. اكتب كودك + اختبره على جهاز حقيقي لو تقدر.
4. ابعت Pull Request مع وصف واضح.

**قواعد ذهبية للمساهمين:**
- 🚫 **ممنوع** إضافة أي بيانات اعتماد أو مفاتيح أو كلمات سر — في الكود أو في الـ Commits.
- 🛡️ **ممنوع** المساس بقواعد حماية ملفات النظام — أي تعديل يضعفها بيترفض.
- ✋ **ممنوع** أي إجراء لا رجعة فيه من غير موافقة المستخدم — ده مبدأ، مش إعداد.
- 🇪🇬 حافظ على النصوص المصرية في الواجهة — دي هوية ميدو.

---

## 📜 التراخيص

### رخصة المشروع

**ميدو مرخّص تحت رخصة MIT** — استخدمه وعدّله ووزّعه بحرية، تجاريًا أو غير تجاريًا، بشرط الإبقاء على نص الرخصة وإشعار حقوق النشر. شوف الملف الكامل: [LICENSE](LICENSE).

```
MIT License — Copyright (c) 2026 Sherif Waheed
```

### تراخيص المكونات (Third-Party Licenses)

المشروع مبني على مجهود مجتمعات مفتوحة المصدر — شكرًا ليهم جميعًا:

| المكوّن | الرخصة | الرابط |
|---|---|---|
| **llama.cpp** (المحرك النيتف) | MIT | https://github.com/ggml-org/llama.cpp/blob/master/LICENSE |
| **Qwen2.5-1.5B-Instruct** (النموذج) | Apache 2.0 | https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct |
| **Qwen2.5 GGUF** (bartowski) | Apache 2.0 | https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF |
| **Shizuku API + Provider 12.1.0** | Apache 2.0 | https://github.com/RikkaApps/Shizuku |
| **AndroidX (Room, Lifecycle, Activity)** | Apache 2.0 | https://developer.android.com/jetpack/androidx |
| **Jetpack Compose + Material 3** | Apache 2.0 | https://developer.android.com/jetpack/compose |
| **Kotlin + Coroutines** | Apache 2.0 | https://kotlinlang.org |
| **Gradle + Android Gradle Plugin** | Apache 2.0 | https://gradle.org |

> كل المكونات دي برخص تسمح بالاستخدام التجاري وإعادة التوزيع — وميدو نفسه MIT، فأنت حر تستخدم المشروع كله بحرية. 🎉

---

## ⚠️ إخلاء مسؤولية

ميدو مشروع تجريبي مفتوح المصدر — بيستخدم خدمة الوصول (AccessibilityService) عشان يقرأ الشاشة ويتفاعل مع التطبيقات **بناءً على أوامرك أنت وبس**. المشروع مش تابع لـ Google أو Samsung أو Meta. استخدمه على مسؤوليتك، وراجع الكود بنفسك قبل ما تثبّت أي نسخة — الكود كله قدامك. 🔍

---

## 💬 تواصل

- 🐛 **بلّغ عن مشكلة:** [Issues](https://github.com/shekomorad991/mido-agent/issues)
- 💡 **اقترح ميزة:** [Discussions](https://github.com/shekomorad991/mido-agent/discussions)
- ⭐ لو عجبك المشروع، دوس نجمة — دي أكتر حاجة بتساعد انتشاره!

---

# 🇬🇧 English

## 📖 What is Mido?

**Mido** is a personal AI agent that lives on your Android phone. Not a canned task app, not a cloud assistant — a **small local brain** (an on-device language model) that understands your free-form commands in Egyptian Arabic, and turns them into real actions: opening apps, reading your messages, cleaning temp files, taking photos and sending them, and learning new routines from you — **all on-device, no cloud, no data leaving your phone.**

The project was born on a **Samsung Galaxy M30s (Android 9, 4 GB RAM)** — an old, modest phone, on purpose: if it runs here, it runs anywhere. 💪

### 🎯 The idea in one line

> **You describe what you want in words — Mido understands it, does it, and if it needs something new, it learns it from you.**

### ✨ Guiding principles

| Principle | Meaning |
|---|---|
| 🏠 **Lives on the phone** | Execution, memory and control are all on-device. No cloud. |
| 🪶 **Small and light** | Minimal battery and memory use. No heavy background work. |
| 🤫 **Quiet** | Speaks only when it has something to report. No chatter, no pointless notifications. |
| 🇪🇬 **Speaks Egyptian Arabic** | All UI text and reports are in Egyptian Arabic. |
| ✅ **Reports briefly** | Standard completion report: "خلصت" ("Done") + one summary line — nothing more. |
| 🔒 **Nothing behind your back** | Every action is logged (time, steps, result), and the persistent notification is always visible. |
| 🛡️ **Safety first** | Any irreversible action (send, delete, pay, publish) needs your approval — always. |

## 🚀 Features

### ✅ Working now

- 🧠 **A real local brain** — Qwen2.5-1.5B via llama.cpp, running on-device (4.3 tok/s on 2 threads, **6.8 tok/s on 4 threads** on the M30s).
- 💬 **Free-command understanding** — not just keywords: "وريلي الرسايل اللي وصلتني", "شوفلي الايميلات", "افتح الجيميل" all open Gmail correctly.
- 📧 **Read & summarize email** — "افتح أول رسالة في الجيميل وقولي بتتكلم عن إيه" → opens the first message, reads it, and summarizes it in two Egyptian-Arabic sentences.
- 📬 **Open Gmail** — opens Gmail and verifies it is on the inbox before reporting "خلصت".
- 🧹 **Temp-file cleanup** — from a **whitelist you fill yourself**; it starts empty, so nothing is deleted without your say.
- 📊 **Built-in brain benchmark** — measures model speed, memory and temperature on your own device.
- ⚡ **Fast router before the brain** — known commands run instantly (<1s) without loading the model.

### 🔨 In progress

- 🎓 **Training mode** — record your steps once, Mido shows what it understood for correction and approval, then the routine is ready.
- 🗣️ **Describe-steps routine builder (the app's original goal)** — describe steps in Arabic, the brain turns them into a structured step list, shows them for your correction and approval, saves them as a routine, and executes supervised.
- 📸 **Camera + WhatsApp routine** — take 3 photos and send them to a friend with your words.
- 🌅 **Morning report** — your day's summary when you wake up.
- 💬 **Code help** — natural language ↔ code, explaining code, and troubleshooting sudden bugs.
- 📚 **50+ everyday routines catalog** — ready-made routines for the things people need most on their phones (coming in the release build).

## 🧠 Choosing the brain model for your phone

Mido runs any llama.cpp-compatible GGUF model. The model is **not bundled in the app** — you download it once (Downloads folder) and pick it in Settings.

| Model | Size | RAM needed | Expected speed | Good for |
|---|---|---|---|---|
| **Qwen2.5-0.5B-Instruct Q4_K_M** | ~350 MB | ~600 MB | Fastest | 📱 2–3 GB RAM devices, Android 9–10 |
| **Qwen2.5-1.5B-Instruct Q4_K_M** ⭐ | ~986 MB | ~1.2 GB | 4–7 tok/s | ✅ **Default — tested on Galaxy M30s (4 GB RAM, Android 9): 6.8 tok/s on 4 threads** |
| Qwen2.5-3B-Instruct Q4_K_M | ~1.9 GB | ~2.4 GB | Slower | 6+ GB RAM devices (untested) |

**Rule of thumb:** 4+ GB RAM → 1.5B. 2–3 GB → 0.5B. Smaller is faster but understands less — try the built-in benchmark screen before settling.

📥 **Download models:** [Hugging Face — bartowski/Qwen2.5-1.5B-Instruct-GGUF](https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF) (`Qwen2.5-1.5B-Instruct-Q4_K_M.gguf`) — put the file in your phone's Downloads folder.

## 🛡️ System-files protection — rooted or not

**This is a core promise of the project, not a side feature.**

Mido **never touches system files** — whether the device is rooted or not:

- 🤖 **Android itself:** `/system` and `/vendor` are read-only mounts; on stock devices `adb root`/`remount` fail anyway.
- 👤 **Limited privileges:** `adb shell` and Shizuku run as the `shell` user (uid 2000) — **not root**. Shizuku grants system-API privileges only, never raw filesystem root.
- 🧹 **Cleanup whitelist:** the cleanup routine deletes only from folders **you specified**; the list starts **empty**. Photos, documents, downloads and WhatsApp folders are protected by name — even inside cache dirs.
- 📁 **Canonical paths:** every path is resolved to its canonical form before deletion, with a guard against symlink escapes.
- 🚫 **Protected extensions:** photos, video, audio, documents, archives and APKs are **never deleted** — even inside cache folders.
- 🐚 **Restricted shell:** allowed system commands are a tiny whitelist (e.g. force-stop by package name) — no raw shell.
- 🖥️ **From the PC:** any PC-side listener exposes whitelisted actions only — never a raw shell on your device.
- ✋ **Approval on every action:** send, delete, pay, publish — all need your explicit approval, one by one.

> **Bottom line:** Mido is an assistant, not a jailbreak tool. Even if your device is rooted, Mido **will not use root** to touch system files — these rules are baked into the code, not into settings.

## 🔐 Privacy

- **100% local:** model, memory (Room) and execution are all on your device. No cloud sync.
- **No data leaves:** your commands, messages and logs are never sent to any server.
- **Wi-Fi only:** mobile data is out of scope — Mido uses Wi-Fi for research and learning only, and only with your permission.
- **Escalation is opt-in:** the external-consultation channel is off by default and opens only with your explicit permission.
- **No passwords or keys in the code:** the project was audited before going public — no credentials anywhere in the code or in Git history.

## 📲 Installation

### From a release (easiest)

1. Download the latest APK from [Releases](https://github.com/shekomorad991/mido-agent/releases).
2. Install it (allow install from unknown sources once).
3. Download the model file (Qwen2.5-1.5B) into Downloads.
4. Open Mido → enable the **Accessibility service** (Settings → Accessibility → Mido) → approve the **battery-optimization exemption**.
5. Try it: type «افتح الجيميل».

> ⚠️ **Updating a debug build:** each CI build generates a new signing key, so installing over the old version fails — **uninstall the old version first, then install the new one.** (Signed release builds don't need this.)

### Build from source

**Requirements:** Android Studio (Ladybug 2024.2+), JDK 17, Android SDK 34, NDK r27c.

```bash
git clone https://github.com/shekomorad991/mido-agent.git
cd mido-agent/app
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Or on Windows: run `Build.bat` from the `app/` folder.

## 📜 Licenses

**Mido is licensed under the MIT License** — use, modify and distribute it freely, commercially or not, as long as you keep the license text and copyright notice. Full text: [LICENSE](LICENSE).

Third-party components: llama.cpp (MIT), Qwen2.5 + GGUF (Apache 2.0), Shizuku (Apache 2.0), AndroidX / Jetpack Compose / Kotlin (Apache 2.0) — see the full table in the Arabic section above. 🎉

## ⚠️ Disclaimer

Mido is an experimental open-source project. It uses an AccessibilityService to read the screen and interact with apps **only on your own commands**. It is not affiliated with Google, Samsung or Meta. Use it at your own risk, and review the code yourself before installing any build — it's all right here. 🔍

---

<p align="center">صُنع بـ ❤️ على Galaxy M30s — Made with ❤️ on a Galaxy M30s</p>
<p align="center">⭐ لو عجبك المشروع دوس نجمة — If you like the project, give it a star!</p>
