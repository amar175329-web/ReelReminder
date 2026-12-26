# Google Cloud Setup for Private Cloud Backup (`appDataFolder`)

**App:** ReelReminder  
**Package name (`applicationId`):** `com.reelreminder.app`  
**Release signing certificate SHA-1:** `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`  
**Release signing certificate SHA-256:** `BD:5A:FE:D8:57:7A:02:22:81:C9:B7:BA:87:3C:B8:DD:92:FA:07:F4:6D:57:1A:61:16:A5:46:46:55:A5:6E:44`  
**OAuth scope used:** `https://www.googleapis.com/auth/drive.appdata` (NON-sensitive — hidden app-only folder in your own Google Drive)  
**Verified from official Google docs (2026-12-26):**
- Store application-specific data: https://developers.google.com/drive/api/guides/appdata
- Drive API scopes: https://developers.google.com/drive/api/guides/api-scopes
- Authorize access on Android (`AuthorizationClient`): https://developer.android.com/identity/sign-in/authorization

> **Verification rules summary:** `drive.appdata` is **Non-sensitive** (NOT Sensitive and NOT Restricted). No CASA security assessment and no demo video review are required. While the OAuth consent screen is in **Testing** mode (personal use, up to 100 test users), you only add your own Gmail address as a Test User — you will see an "Unverified app" screen once on consent, which is expected and safe for your own project. Brand verification is only required if you later publish the app publicly to arbitrary users.

---

## Click-by-click setup (about 5 minutes)

1. Open [Google Cloud Console](https://console.cloud.google.com/) and sign in with your own Google account.
2. Top bar → click the project selector → **New Project** → name it `ReelReminder Backup` → **Create** → switch to it.
3. Left menu → **APIs & Services** → **Library**.
4. Search **Google Drive API** → click it → click **Enable**.
5. Left menu → **Google Auth Platform** (or **APIs & Services → OAuth consent screen**):
   - **Audience / User type:** choose **External**.
   - **App name:** `ReelReminder`
   - **User support email:** your Gmail address.
   - **Developer contact email:** your Gmail address.
   - Click **Save and Continue**.
6. **Data Access / Scopes:**
   - Click **Add or Remove Scopes**.
   - Manually add / select ONLY:
     `https://www.googleapis.com/auth/drive.appdata`
   - Click **Update** → **Save and Continue**.
   - *(Do NOT add `drive`, `drive.readonly`, `email`, or `profile`.)*
7. **Audience / Test users:**
   - Keep publishing status on **Testing**.
   - Under **Test users**, click **+ Add users** → enter your own Gmail address → **Save**.
8. Left menu → **APIs & Services → Credentials** (or **Google Auth Platform → Clients**):
   - Click **+ Create Credentials → OAuth client ID**.
   - **Application type:** **Android**.
   - **Name:** `ReelReminder Release`.
   - **Package name:** `com.reelreminder.app`
   - **SHA-1 certificate fingerprint:**
     `F6:8F:2B:1D:DD:48:06:08:9D:ED:65:1C:25:E0:12:14:C3:B0:70:8F`
   - Click **Create**.
   - *(Note: Android OAuth clients do NOT produce a client secret to paste into the app — Google verifies your APK's package name + signing SHA-1 automatically via Play Services!)*
9. Wait ~2–5 minutes for propagation, then on your phone open **ReelReminder → Settings → Private Cloud Backup (Google Drive) → Connect**.

> **Optional (for local debug builds only):** Repeat step 8 with name `ReelReminder Debug`, same package name `com.reelreminder.app`, and your local debug keystore SHA-1 (`keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android`).
> **Uninstall warning (official Google Drive `appDataFolder` rule):** Google automatically deletes an app's hidden `appDataFolder` when the user uninstalls the app from their Drive / device. Always export a local JSON backup (**Settings → Data & Privacy → Export JSON**) before uninstalling or switching devices.
> **Do NOT commit or paste any OAuth client IDs/secrets or tokens in chat.** You only need to confirm `"CLOUD SETUP DONE"` when finished.
