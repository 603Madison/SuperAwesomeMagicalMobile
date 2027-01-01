# SuperAwesomeMagicalMobile product configuration.
#
# Reaches every LineageOS product through vendor/extra/product.mk, which
# LineageOS inherits before its own config. Each area has its own file below so
# they can change independently.

SAMA_VENDOR := vendor/sama

# ---------------------------------------------------------------- look and feel
# Lexend is the system font (D6, D24). The font itself is wired in by
# patches/frameworks/base (font config generator) and patches/external/roboto-fonts.
# The other three (and Roboto) can be picked in Settings > Display > Font (SamaFonts, D90).
PRODUCT_PACKAGES += \
    Lexend-VF.ttf \
    Lexend-Product.ttf \
    AtkinsonHyperlegibleNext-VF.ttf \
    OpenDyslexic-Regular.otf \
    OpenDyslexic-Bold.otf \
    SamaFonts \
    SamaFrameworkOverlay \
    SamaSettingsOverlay \
    SamaSetupWizardOverlay \
    SamaSystemUIOverlay
# The system font list only loads fonts from /system/fonts. Emulator and GSI
# products forbid product makefiles from adding to /system unless allowed.
PRODUCT_ARTIFACT_PATH_REQUIREMENT_ALLOWED_LIST += \
    system/fonts/Lexend-VF.ttf \
    system/fonts/AtkinsonHyperlegibleNext-VF.ttf \
    system/fonts/OpenDyslexic-Regular.otf \
    system/fonts/OpenDyslexic-Bold.otf

# Boot animation: the SuperAwesomeMagical sparkles on slate (tools/make-bootanimation.py).
ifneq ($(wildcard $(SAMA_VENDOR)/branding/bootanimation.zip),)
TARGET_BOOTANIMATION := $(SAMA_VENDOR)/branding/bootanimation.zip
endif

# ---------------------------------------------------------------- network
# SAM Network: built-in WireGuard profiles, per-app VPN, and a VPN rule for each
# network (D26, D37). Shown in Settings > Network & internet.
PRODUCT_PACKAGES += \
    SamaNetwork

# SAM Wellbeing: screen-time schedules, daily limits and a dashboard (our own,
# since Google's Digital Wellbeing is proprietary and not in AOSP).
PRODUCT_PACKAGES += \
    SamaWellbeing

# SAM Logs: why an app stopped, in plain words, and the phone's log. "Show details" in Android's
# crash pop-ups opens it (ro.error.receiver.default, a frameworks/base patch). Nothing is sent.
PRODUCT_PACKAGES += \
    SamaLogs
PRODUCT_PRODUCT_PROPERTIES += \
    ro.error.receiver.default=org.superawesomemagical.logs

# Background activity (D84): what uses the battery while the screen is off, in plain
# words. Shown in Settings > Battery. No internet permission.
PRODUCT_PACKAGES += \
    SamaBackground

# Servers this phone uses (D88): ours, yours or off for the internet check, the clock and network
# location. Shown in Settings > Network & internet. Network location is off until it's turned on.
PRODUCT_PACKAGES += \
    SamaServers

# Finding towns and ZIP codes by name (D109), for every app that uses Android's Geocoder. The list
# is on the phone: no internet permission.
PRODUCT_PACKAGES += \
    SamaPlaces

# Protection level (D89): Relaxed, Balanced or Hardened in one tap. In Settings > Security &
# privacy > More security & privacy, and as a page of the setup wizard. No internet permission.
PRODUCT_PACKAGES += \
    SamaProtection

# AI (D95): your own AI server or the Anthropic API, for the assistant and for apps you allow, with
# a list of exactly what was sent. Shown in Settings > System. Off until it's set up.
PRODUCT_PACKAGES += \
    SamaAi

# Quiet unknown callers (D107): numbers you don't know don't ring, and a missed one can be answered
# with a ready-made text. Shown in Settings > Notifications. Off until it's turned on.
PRODUCT_PACKAGES += \
    SamaCalls

# SAM Home: the SAM greeting widget, like the greeting card on SuperAwesomeMagicalLinux's
# dashboard (D67). A new phone's first home screen starts with it.
PRODUCT_PACKAGES += \
    SamaHome

# System updates (D60): LineageOS's Updater, which D45 left out because it checks LineageOS's
# servers, comes back pointed at our own update list on GitHub (the zips are GitHub Releases).
# It checks on its own schedule and downloads in the background; installing is one tap.
PRODUCT_PACKAGES += \
    Updater
# The folder it downloads into (/data/lineageos_updates) is made at boot by this file. Without
# it every download, and "Install local update", fails with "Download error".
PRODUCT_COPY_FILES += \
    vendor/lineage/prebuilt/common/etc/init/init.lineage-updater.rc:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/init/init.lineage-updater.rc
PRODUCT_PRODUCT_PROPERTIES += \
    lineage.updater.uri=https://raw.githubusercontent.com/603Madison/SuperAwesomeMagicalMobile/ota/{device}.json

# SAM Mock Location: a developer tool that feeds a chosen position through Android's own
# mock location feature (Developer options > Select mock location app). D58.
PRODUCT_PACKAGES += \
    SamaMockLocation

# Emulator builds only: let its Wi-Fi change MAC addresses, so custom MACs (D38)
# can be tested before anything goes to the phone.
ifneq ($(findstring sdk_phone,$(TARGET_PRODUCT)),)
PRODUCT_PACKAGES += SamaEmulatorWifiOverlay
endif

# ---------------------------------------------------------------- privacy
# No Google by default (D45). The network check and the Certificate
# Transparency log list use our own server (patches/packages/modules), network
# time uses Cloudflare and the NTP Pool (SamaFrameworkOverlay), and init.sama.rc
# turns off remote key provisioning. LineageOS's stats upload is removed by a patch
# (packages/apps/LineageParts); its Updater is left out of LineageOS's config
# (vendor/lineage) and added back above, pointed at our own update list (D60).
PRODUCT_PACKAGES += \
    init.sama.rc

# Default runtime permissions for our preinstalled apps, e.g. notifications for Fossify Clock.
# Not fixed, so people can change them. (Clock also starts out "Unrestricted" for battery:
# config_samaDefaultUnrestrictedBatteryApps, a frameworks/base patch.)
PRODUCT_PACKAGES += \
    sama_default_permissions.xml

# ---------------------------------------------------------------- areas
$(call inherit-product-if-exists, $(SAMA_VENDOR)/config/apps.mk)
$(call inherit-product-if-exists, $(SAMA_VENDOR)/config/features.mk)
