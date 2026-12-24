# SocialCanvas Android

> مشروع تطبيق Android مستقل لإدارة تجربة Facebook الشخصية عبر واجهة عربية أصلية، مع استخدام Facebook Login وMeta Graph API الرسميين فقط.

## حالة هذا الفرع

هذا الفرع مخصص حصراً لتطوير SocialCanvas ولا يغيّر ملفات الفرع الأصلي `main`.

- اسم الفرع: `socialcanvas-development`
- المستودع الحاضن: `Smart-Shepherd`
- التطبيق: `com.socialcanvas.app`
- المنصة: Android / Kotlin / Jetpack Compose
- التكامل المخطط: Facebook Android SDK وMeta Graph API
- البناء: GitHub Actions Debug APK

## حدود التكامل الرسمية

تسجيل الدخول لا يمنح وصولاً كاملاً إلى حساب Facebook الشخصي. الوصول إلى المنشورات أو بيانات أخرى يتوقف على الصلاحيات ومراجعة Meta وخصوصية الحساب. لا توفر واجهات Meta العامة وصولاً شاملاً إلى رسائل Messenger الشخصية أو القصص أو كل إشعارات الحساب، ولا تسمح بالنشر الصامت على الملف الشخصي الشخصي. يجب فتح التطبيق الرسمي للوظائف غير المتاحة.

## إعداد Meta

قبل اختبار تسجيل الدخول الحقيقي، أنشئ تطبيقاً في Meta for Developers، وأضف Facebook Login لنظام Android، وسجّل الحزمة `com.socialcanvas.app` ومفتاح Android Key Hash. أضف GitHub Actions secrets باسم `META_APP_ID` و`META_CLIENT_TOKEN`. لا تضع App Secret أو كلمة مرور Facebook أو access token في ملفات المصدر.

## متطلبات البناء

- JDK 17
- Gradle 8.9
- Android SDK / compileSdk 35

## ملاحظة صريحة

هذا الفرع بدأ الآن كمساحة عمل منفصلة. لم يُرفع إليه بعد كامل مصدر التطبيق، ولم يُبنَ APK أو يُختبر على جهاز. لا تعتبر التطبيق جاهزاً للتثبيت حتى يكتمل رفع الملفات وينجح GitHub Actions ويُختبر APK فعلياً.