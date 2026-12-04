# Preinstalled apps: F-Droid as the store (D7) and our own apps.
#
# The APKs never go in git. build/fetch-apps downloads them into
# ~/projects/android/prebuilt-apps with a generated Android.bp and apps.mk, and
# 'sama-build apply' copies that folder to vendor/sama/prebuilt/apps. Its apps.mk
# lists exactly the modules that were fetched, so a missing APK can't break the
# build. If the folder is missing, the ROM builds without these apps.
-include vendor/sama/prebuilt/apps/apps.mk

# F-Droid config (vendor/sama/fdroid): our F-Droid repos pre-added and enabled,
# and F-Droid as the update owner of the preinstalled apps it publishes, so their
# updates install silently. F-Droid 2.x dropped the Privileged Extension (D7), so
# it isn't bundled; the user grants F-Droid "install unknown apps" once.
# F-Droid installs and updates without first sending people to "Install unknown
# apps" (SamaInstallSourcesService in frameworks/base; D7).
PRODUCT_PRODUCT_PROPERTIES += \
    ro.sama.install_sources_allowed=org.fdroid.fdroid

PRODUCT_PACKAGES += \
    sama_fdroid_additional_repos.json \
    sama_fdroid_additional_repos.xml \
    sama-fdroid-update-ownership.xml

# AARE, the car system (D55): built by 'sama-build aare' into ~/projects/android/prebuilt-aare,
# copied to vendor/sama/prebuilt/aare by 'sama-build apply'.
-include vendor/sama/prebuilt/aare/aare.mk

# SAM Voice, the text-to-speech engine with Kokoro's voices (D64): built by 'sama-build voice'
# into ~/projects/android/prebuilt-voice, copied to vendor/sama/prebuilt/voice by 'sama-build apply'.
-include vendor/sama/prebuilt/voice/voice.mk

# SAM Wallpapers, the wallpaper pack and daily spotlight (D66): built by 'sama-build wallpapers'
# into ~/projects/android/prebuilt-wallpapers, copied to vendor/sama/prebuilt/wallpapers by apply.
-include vendor/sama/prebuilt/wallpapers/wallpapers.mk

# Sandboxed Google Play's compat layer (D10, D53): staged by 'sama-build gmscompat' into
# ~/projects/android/prebuilt-gmscompat, copied to vendor/sama/prebuilt/gmscompat by 'sama-build apply'.
# Nothing from Google is included; people who want Play install it themselves (D54).
-include vendor/sama/prebuilt/gmscompat/gmscompat.mk
