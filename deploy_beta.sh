#!/usr/bin/env bash
set -euo pipefail

# ---------------------------------------------------------------------------
# deploy_beta.sh — build + sign + upload to Play Store beta
# ---------------------------------------------------------------------------
# Required env vars (or edit defaults below):
#   KEYSTORE_PATH         path to your .jks keystore
#   KEY_ALIAS    1248         key alias inside the keystore
#   KEY_STORE_PASSWORD    keystore password
#   KEY_PASSWORD          key password
#   SERVICE_ACCOUNT_JSON  path to Google Play service account JSON
# ---------------------------------------------------------------------------

: "${KEYSTORE_PATH:?Set KEYSTORE_PATH}"
: "${KEY_ALIAS:?Set KEY_ALIAS}"
: "${KEY_STORE_PASSWORD:?Set KEY_STORE_PASSWORD}"
: "${KEY_PASSWORD:?Set KEY_PASSWORD}"
: "${SERVICE_ACCOUNT_JSON:=service_account.json}"

AAB_UNSIGNED="app/build/outputs/bundle/adsRelease/app-ads-release.aab"
AAB_SIGNED="app/build/outputs/bundle/adsRelease/app-ads-release-signed.aab"

if [[ ! -f app/src/main/res/values/private_strings.xml ]]; then
  echo "Missing app/src/main/res/values/private_strings.xml (real AdMob ids: banner_app_id, banner_ad_unit_id)" >&2
  exit 1
fi

echo "==> Building release AAB..."
./gradlew bundleAdsRelease

echo "==> Signing AAB..."
"$JAVA_HOME/bin/jarsigner" \
  -verbose \
  -sigalg SHA256withRSA \
  -digestalg SHA-256 \
  -keystore "$KEYSTORE_PATH" \
  -storepass "$KEY_STORE_PASSWORD" \
  -keypass "$KEY_PASSWORD" \
  -signedjar "$AAB_SIGNED" \
  "$AAB_UNSIGNED" \
  "$KEY_ALIAS"

echo "==> Uploading to Play Store beta..."
fastlane supply \
  --aab "$AAB_SIGNED" \
  --package_name "com.asdamp.x_day" \
  --track beta \
  --json_key "$SERVICE_ACCOUNT_JSON" \
  --skip_upload_apk \
  --skip_upload_metadata \
  --skip_upload_changelogs \
  --skip_upload_images \
  --skip_upload_screenshots

echo "==> Done. AAB deployed to beta track."
