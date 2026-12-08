VRPD-19 கூவாடு (Koovadu) MPCS — Native Kotlin Android App (Retrofit 2 + OkHttp + Material 3)
=============================================================================================

STEP 1 — UPDATE YOUR FLASK BACKEND ON cPANEL:
1. Extract `aavin1-python-v5-mobile-api-update.zip` into `/home/<user>/aavinpy/` (overwrites `app.py` only;
   keeps `db_settings.json` and `uploads/` intact).
2. In cPanel -> Setup Python App -> click Restart on `aavinpy`.

STEP 2 — BUILD THE NATIVE ANDROID APK:
Option A (Android Studio):
- Extract `AAVIN_VRPD19_Android_Native_Retrofit.zip`, open in Android Studio, and click Build -> Build APK(s).

Option B (GitHub Actions — Free Online Build):
- Push all extracted files (including `.github/workflows/build-apk.yml`) to a GitHub repo.
- Open GitHub -> Actions -> Build Native Android APK -> download `VRPD19-AAVIN-Native-APK`.

API ENDPOINTS USED (https://smitpark.co.in/aavinpy/):
- POST /api/mobile/login          -> Returns signed Bearer token + user role (admin / operator)
- GET  /api/mobile/members        -> Returns member list + KPI stats (supports q, kyc_status filters)
- POST /api/mobile/members/save   -> Multipart Add/Edit member + Photo/Aadhaar/PAN/Ration/Passbook files
- POST /api/mobile/members/delete -> Admin-only delete
- POST /api/mobile/open-lookup    -> Public existing Member ID lookup
- POST /api/mobile/open-save      -> Public self-registration & existing member KYC update
