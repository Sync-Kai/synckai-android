# Play internal app sharing

Each push whose tests and lint pass is uploaded to [internal app sharing](https://support.google.com/googleplay/android-developer/answer/9844679): the run's summary holds a link that installs the APK from the Play Store, valid 60 days. Nothing is published, and only the people with the link and the internal app sharing setting can install it.

GitHub signs in to Google with a short-lived token (Workload Identity Federation): there is no key to store. The `play` job is skipped until the setup below is done.

## Setup, once

1. In [Google Cloud Shell](https://shell.cloud.google.com), signed in with the owner's account:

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

2. Play Console › Users and permissions › Invite new users: the `PLAY_SERVICE_ACCOUNT` address, with the account permission "Release apps to testing tracks" only.
3. GitHub › Settings › Secrets and variables › Actions › Variables: create `PLAY_IDENTITY_PROVIDER` and `PLAY_SERVICE_ACCOUNT` with the two values printed in step 1. Neither is a secret.
