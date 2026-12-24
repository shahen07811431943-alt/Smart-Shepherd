# SocialCanvas Android

تطبيق Android مستقل بواجهة عربية أصلية مبنية باستخدام Kotlin وJetpack Compose، مع تسجيل الدخول عبر Facebook Android SDK واستخدام Meta Graph API للبيانات التي تسمح بها الصلاحيات.

## الموجود في هذا الفرع

- تطبيق Android أصلي، وليس WebView.
- واجهة عربية للأقسام الرئيسية والملف الشخصي والرسائل والإعدادات.
- Facebook Login / Logout.
- جلب الاسم والمعرّف والصورة والبريد إذا أعادته Meta ووافق المستخدم.
- طلب قراءة منشورات الحساب عبر `user_posts` عند طلب المستخدم، ثم عرض النتائج المتاحة.
- فتح روابط المنشورات في Facebook.
- مشاركة النص عبر Android Sharesheet، مع اختيار المستخدم للتطبيق المستهدف.
- روابط لفتح Facebook وMessenger الرسميين.
- Workflow لبناء Debug APK على GitHub Actions.
- ملف سياسة خصوصية أولي في `PRIVACY.md`.

## إعداد تسجيل الدخول الحقيقي

1. أنشئ تطبيقاً في [Meta for Developers](https://developers.facebook.com/).
2. أضف Facebook Login لنظام Android.
3. سجّل package name: `com.socialcanvas.app` ومفتاح Android Key Hash.
4. أضف GitHub Actions secrets باسم `META_APP_ID` و`META_CLIENT_TOKEN`.
5. شغّل Workflow باسم **SocialCanvas Android APK** من تبويب Actions أو ادفع تعديلاً إلى فرع `socialcanvas-development`.

لا تضع App Secret أو كلمة مرور Facebook أو Access Token داخل المصدر.

## قيود Meta المهمة

- لا توجد واجهة عامة تسمح لتطبيق طرف ثالث بقراءة كل رسائل Messenger الشخصية.
- لا توجد واجهة عامة تتيح النشر الصامت على الملف الشخصي الشخصي.
- `user_friends` لا يعيد قائمة الأصدقاء الكاملة؛ فقط الأصدقاء الذين يستخدمون التطبيق نفسه ووافقوا.
- القصص والخلاصة والإشعارات الشخصية ليست متاحة كلها عبر Graph API.
- صلاحيات مثل `user_posts` قد تتطلب App Review وموافقة Meta. تسجيل الدخول وحده لا يضمن الوصول إليها.
- الوظائف غير المتاحة تُفتح في تطبيقات Meta الرسمية بدلاً من عرض بيانات وهمية.

## البناء

يتطلب JDK 17 وGradle 8.9 وAndroid SDK / compileSdk 35. الناتج المتوقع من البناء الناجح:

`app/build/outputs/apk/debug/app-debug.apk`

## حالة التسليم

المصدر الأساسي وملفات Gradle وManifest وWorkflow موجودة في هذا الفرع. لم أعتبر التطبيق مكتملاً أو APK جاهزاً قبل نجاح GitHub Actions والتحقق من تثبيته وتشغيله على جهاز Android فعلي. كما أن إعداد Meta App ID وClient Token وKey Hash مطلوب لاختبار تسجيل الدخول الحقيقي.

هذا المشروع ليس بديلاً كاملاً لتطبيق Facebook الرسمي، بسبب حدود واجهات Meta للحسابات الشخصية.
