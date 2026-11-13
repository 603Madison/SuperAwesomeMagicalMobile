# SuperAwesomeMagicalAndroid product configuration.
#
# Reaches every LineageOS product through vendor/extra/product.mk, which
# LineageOS inherits before its own config. Each area has its own file below so
# they can change independently.

SAMA_VENDOR := vendor/sama

# ---------------------------------------------------------------- look and feel
# Lexend is the system font (D6, D24). The font itself is wired in by
# patches/frameworks/base (font config generator) and patches/external/roboto-fonts.
PRODUCT_PACKAGES += \
    Lexend-VF.ttf \
    SamaFrameworkOverlay \
    SamaSettingsOverlay
# The system font list only loads fonts from /system/fonts. Emulator and GSI
# products forbid product makefiles from adding to /system unless allowed.
PRODUCT_ARTIFACT_PATH_REQUIREMENT_ALLOWED_LIST += system/fonts/Lexend-VF.ttf

# Boot animation: the SuperAwesomeMagical sparkles on slate (tools/make-bootanimation.py).
ifneq ($(wildcard $(SAMA_VENDOR)/branding/bootanimation.zip),)
TARGET_BOOTANIMATION := $(SAMA_VENDOR)/branding/bootanimation.zip
endif

# ---------------------------------------------------------------- areas
$(call inherit-product-if-exists, $(SAMA_VENDOR)/config/apps.mk)
$(call inherit-product-if-exists, $(SAMA_VENDOR)/config/features.mk)
