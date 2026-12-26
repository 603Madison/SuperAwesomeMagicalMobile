# The Clicks Communicator, staged (D100): our generic system image plus what we know about the phone.
# The phone keeps its own kernel and drivers, so this needs no device tree. Never run on a real one:
# docs/clicks-communicator.md says what's known, what isn't, and what to do on the first day.
$(call inherit-product, vendor/lineage/build/target/product/lineage_gsi_arm64.mk)

PRODUCT_NAME := lineage_sama_communicator

# It has a physical keyboard.
PRODUCT_PACKAGES += SamaCommunicatorOverlay
