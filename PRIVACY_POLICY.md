# CycleCare Privacy Policy

**Effective Date:** November 29, 2026  
**Developer:** vijjujoyboy (Independent Developer)  
**Support & Privacy Contact:** cyclecareassit@gmail.com  
**Web Version:** https://vijjujoyboy.github.io/CycleCare/privacy-policy.html  
**Legal Center:** https://vijjujoyboy.github.io/CycleCare/  
**Data Deletion Guide:** https://vijjujoyboy.github.io/CycleCare/data-deletion.html

CycleCare is an always-free, ad-free, local-first menstrual cycle and wellness tracking app for Android.

## Key Privacy Commitments
1. **Encrypted On-Device Storage:** All health logs, optional display name, symptoms, pain records, fertility observations, visit notes, and reminders are stored locally on your device inside a SQLCipher-encrypted Room SQLite database with keys wrapped by Android Keystore (AES-256-GCM). Cloud backups and device transfer extraction of app databases are disabled (`allowBackup="false"`).
2. **Zero Ads, Zero Analytics, Zero Data Selling:** CycleCare contains no advertising SDKs, no third-party analytics trackers, and never sells, rents, or brokers your data.
3. **100% On-Device Predictions:** Cycle and ovulation estimates use local statistical calculations and an embedded TensorFlow Lite model.
4. **Optional Android Health Connect (Limited Use Compliant):** Only runs when you grant granular permissions (`READ_MENSTRUATION`, `WRITE_MENSTRUATION`, `READ_BASAL_BODY_TEMPERATURE`, `READ_STEPS`, `READ_EXERCISE`) and tap Sync/Export. Health Connect data stays locally encrypted and is never used for ads or sold.
5. **Optional Gemini AI Insights (Off by Default):** Only when you explicitly enable AI Insights and tap **Analyze**, de-identified summary counts or selected reflection text are sent over HTTPS via Firebase AI Logic (protected by Firebase App Check) solely to return your requested wellness summary.
6. **Full User Control & Deletion:** Lock the app with PIN/Biometrics + Hide-in-Recents, or erase all local records and keys anytime via **My Health → Delete all local data** (see https://vijjujoyboy.github.io/CycleCare/data-deletion.html).
7. **Age 13+ & Medical Disclaimer:** Intended for users 13+ (or regional digital consent age). CycleCare is not a medical device or contraceptive.
