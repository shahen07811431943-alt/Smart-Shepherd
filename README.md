# SocialCanvas Android

تطبيق Android مستقل بواجهة عربية أصلية مبنية باستخدام Kotlin وJetpack Compose، مع تسجيل الدخول عبر Facebook Android SDK واستخدام Meta Graph API للبيانات التي تسمح بها الصلاحيات.

## الموجود في هذا الفرع

- تطبيق Android أصلي، وليس WebView.
- واجهة عربية للأقسام الرئيسية والملف الشخصي والرسائل والإعدادات.
- Facebook Login / Logout.
- جلب الاسم والمعرّف والصورة والبريد إذا أعادته Meta ووافق المستخدم.
- أقسام بيانات حقيقية للمنشورات والصور والفيديوهات والأصدقاء المتاحين عبر Graph API، مع طلب الصلاحية لكل قسم عند الحاجة.
- تحميل صفحات Graph API باستخدام مؤشر `after` وزر «تحميل المزيد».
- عرض أخطاء Meta كما هي بدلاً من توليد بيانات تجريبية.
- فتح روابط المنشورات في Facebook.
- مشاركة النص عبر Android Sharesheet، مع اختيار المستخدم للتطبيق المستهدف.
- روابط لفتح Facebook وMessenger الرسميين.
- Workflow لبناء Debug APK على GitHub Actions.
- ملف سياسة خصوصية أولي في `PRIVACY.md`.

## إعداد تسجيل الدخول الحقيقي

1. أنشئ تطبيقاً في [Meta for Developers](https://developers.facebook.com/).
2. أضف Facebook Login لنظام Android.
3. سجّل package name: `com.socialcanvas.app` ومفتاح Android Key Hash. كل تشغيل للـ Workflow يعرض Key Hash المطابق لمفتاح توقيع Debug المستخدم في بناء APK ضمن ملخص التشغيل (Summary). انسخه حرفياً إلى إعدادات Facebook Login > Android Key Hashes في Meta Developers.
4. أضف GitHub Actions secrets باسم `META_APP_ID` و`META_CLIENT_TOKEN`.
5. شغّل Workflow باسم **SocialCanvas Android APK** من تبويب Actions أو ادفع تعديلاً إلى فرع `socialcanvas-development`.
6. بعد نجاح البناء، نزّل `socialcanvas-debug-apk` وثبّت `app-debug.apk`. يجب أن يكون Key Hash المسجل في Meta مطابقاً للذي يظهر في ملخص البناء. أضف حسابك إلى أدوار التطبيق (Admin/Developer/Tester) أثناء الاختبار إذا كانت الصلاحيات في وضع التطوير.
7. إذا غيّرت مفتاح التوقيع أو بنيت نسخة Release بمفتاح مختلف، احسب وسجّل Key Hash لذلك المفتاح أيضاً.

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

## الوظائف المتاحة وحدود الوصول

يطلب التطبيق `user_posts` و`user_photos` و`user_videos` و`user_friends` عند فتح القسم المختص. موافقة المستخدم وحدها لا تضمن إتاحة الصلاحية؛ يجب أن تكون الصلاحية معتمدة ومفعّلة لتطبيق Meta، وقد تتطلب App Review. قائمة الأصدقاء من `/me/friends` محدودة بالأصدقاء الذين يستخدمون التطبيق نفسه ووافقوا عليه. الصفحات التالية تُحمّل عبر مؤشر Graph API عندما توفره الاستجابة. لا توجد بيانات تجريبية عند فشل الطلب.

## حالة التسليم

المصدر الأساسي وملفات Gradle وManifest وWorkflow موجودة في هذا الفرع. لم أعتبر التطبيق مكتملاً أو APK جاهزاً قبل نجاح GitHub Actions والتحقق من تثبيته وتشغيله على جهاز Android فعلي. كما أن إعداد Meta App ID وClient Token وKey Hash مطلوب لاختبار تسجيل الدخول الحقيقي.

هذا المشروع ليس بديلاً كاملاً لتطبيق Facebook الرسمي، بسبب حدود واجهات Meta للحسابات الشخصية.


## التقاط إشعارات Facebook وMessenger (اختياري)
أضيفت خدمة Android NotificationListenerService. بعد تثبيت التطبيق يمكن للمستخدم فتح إعدادات «الوصول إلى الإشعارات» ومنح SocialCanvas الإذن يدوياً. تلتقط الخدمة فقط الإشعارات التي يعرضها Android من الحزمتين الرسميتين `com.facebook.katana` و`com.facebook.orca`، وتحفظ العنوان والنص محلياً بحد أقصى 100 إشعار. هذا لا يمنح وصولاً إلى رسائل Messenger أو إشعارات لا يعرضها Android، ويمكن إلغاء الإذن من إعدادات النظام.
