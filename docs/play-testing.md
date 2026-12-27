# Google Play internal testing

Each push to `develop` whose tests, lint and bundle pass is released to the [internal testing track](https://support.google.com/googleplay/android-developer/answer/9845334): the testers (100 at most) get it as a normal Play Store update. Nothing is public.

Google signs what testers install (Play App Signing). The upload key only proves that a bundle comes from us; if it is lost, Google can reset it. GitHub signs in to Google with a short-lived token (Workload Identity Federation), so there is no Google key to store. The `play` job is skipped until the setup below is done.

Internal app sharing was tried first (2026-12-26): it refuses an app that is not published yet.

## Setup, once

1. Upload key, in [Google Cloud Shell](https://shell.cloud.google.com):

   ```bash
   PASS=$(openssl rand -hex 24)
   keytool -genkeypair -keystore synckai-upload.jks -storetype PKCS12 -alias upload -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=SyncKai" -storepass "$PASS"
   echo "UPLOAD_PASSWORD:"; echo "$PASS"
   echo "UPLOAD_KEYSTORE:"; base64 -w0 synckai-upload.jks; echo
   cloudshell download synckai-upload.jks
   ```

   Create the two values as GitHub **secrets** (Settings › Secrets and variables › Actions › Secrets). Keep the file and the password in a password manager, never in the repository.

2. Play Console › Create app: name "SyncKai", app, free. Its package name is `app.synckai.android`, for good.
3. First release by hand, because Google only accepts drafts from the API before it: download `synckai-release-bundle` from a CI run started after step 1, then Testing › Internal testing › Create new release › `app-release.aab`. Add the testers' addresses, roll out, and open the invitation link on the phone.
4. In [Google Cloud Shell](https://shell.cloud.google.com), signed in with the owner's account:

   ```bash
   P=synckai-android-$RANDOM
   gcloud projects create $P --name="SyncKai Android" && gcloud config set project $P
   gcloud services enable androidpublisher.googleapis.com iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com
   gcloud iam service-accounts create github-play --display-name="GitHub Play upload"
   gcloud iam workload-identity-pools create github --location=global
   gcloud iam workload-identity-pools providers create-oidc synckai --location=global --workload-identity-pool=github \
     --issuer-uri=https://token.actions.githubusercontent.com \
     --attribute-mapping="google.subject=assertion.sub,attribute.repository_id=assertion.repository_id" \
     --attribute-condition="assertion.repository_id=='1512912567'"
   N=$(gcloud projects describe $P --format='value(projectNumber)')
   gcloud iam service-accounts add-iam-policy-binding github-play@$P.iam.gserviceaccount.com --role=roles/iam.workloadIdentityUser \
     --member="principalSet://iam.googleapis.com/projects/$N/locations/global/workloadIdentityPools/github/attribute.repository_id/1512912567"
   echo "PLAY_IDENTITY_PROVIDER = projects/$N/locations/global/workloadIdentityPools/github/providers/synckai"
   echo "PLAY_SERVICE_ACCOUNT = github-play@$P.iam.gserviceaccount.com"
   ```

5. Play Console › Users and permissions › Invite new users: the `PLAY_SERVICE_ACCOUNT` address, for the SyncKai app only, with the permission "Release apps to testing tracks".
6. GitHub › Settings › Secrets and variables › Actions › **Variables**: create `PLAY_IDENTITY_PROVIDER` and `PLAY_SERVICE_ACCOUNT` with the two values printed in step 4. Neither is a secret.
