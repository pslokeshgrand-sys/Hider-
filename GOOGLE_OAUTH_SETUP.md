# Google OAuth & Google Drive Backup Setup

Glass Vault uses official **Google Identity Services (Credential Manager + AuthorizationClient)** and the **Google Drive REST API v3** scoped strictly to `https://www.googleapis.com/auth/drive.appdata`. It never asks for or stores a user's Gmail password.

## 1. Create a Google Cloud Project & Enable Drive API
1. Open the [Google Cloud Console](https://console.cloud.google.com/).
2. Create or select a project for Glass Vault.
3. Go to **APIs & Services → Library** and enable **Google Drive API**.

## 2. Configure the OAuth Consent Screen
1. Go to **APIs & Services → OAuth consent screen**.
2. Choose **External** (or Internal for Workspace).
3. Enter App Name (`Glass Vault`), support email, and developer contact email.
4. Add the restricted scope: `https://www.googleapis.com/auth/drive.appdata`.
5. Under **Test users**, add your Gmail address while the app is in Testing mode.

## 3. Create OAuth 2.0 Client IDs
Create **two** OAuth 2.0 Client IDs under **APIs & Services → Credentials**:
1. **Android Client ID**:
   - Package name: `com.aistudio.glassvault.qkzrmt`
   - SHA-1 certificate fingerprint: run `./gradlew :app:signingReport` and copy the debug/release SHA-1.
2. **Web Application Client ID**:
   - Copy the generated `xxxx.apps.googleusercontent.com` Web Client ID.

## 4. Provide the Web Client ID to Glass Vault
- **In AI Studio**: Open **Settings → Secrets** and add `GOOGLE_OAUTH_CLIENT_ID` with your Web Client ID.
- **In local Android Studio**: Create `.env` (git-ignored) containing `GOOGLE_OAUTH_CLIENT_ID=your-web-client-id.apps.googleusercontent.com`, or set `google_oauth_web_client_id` in `app/src/main/res/values/strings.xml`.
- **In GitHub Actions**: Add `GOOGLE_OAUTH_CLIENT_ID` to your repository Secrets.

## Security Guarantees
- Every photo, video, and manifest is encrypted on-device with **PBKDF2-HMAC-SHA256 + AES-256-GCM** using your recovery key before uploading.
- Only Google Drive's hidden `appDataFolder` space is accessed.
- Losing your recovery key may make encrypted cloud backups permanently unrecoverable.
