# Respite FCM Cloud Functions

دوال Firebase السحابية (v2) لإرسال إشعارات فورية منبثقة (FCM High Priority) عند تعديل جدول الخفارة أو الإجازات أو بيانات الأفراد أو حالات الأعضاء.

تستهدف قاعدة البيانات المسماة تلقائياً:
`ai-studio-android-c410e9f1-087e-4b10-b984-d5a026942d03`

## خطوات التفعيل (مرة واحدة)

تأكد من تفعيل خطة Blaze على مشروع Firebase وتثبيت `firebase-tools`:

```bash
cd functions && npm install && cd ..
firebase deploy --only firestore:rules,functions
```

> عند تغيير أي رمز جهاز غير صالح أو حذف التطبيق من الهاتف، تقوم الدوال تلقائياً بحذف الرمز القديم من `fcm_tokens` للحفاظ على نظافة القاعدة.
