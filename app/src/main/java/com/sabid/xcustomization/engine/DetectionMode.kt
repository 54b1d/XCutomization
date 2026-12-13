package com.sabid.xcustomization.engine

enum class DetectionMode(val title: String, val description: String) {
    CLASSIC_BACK_TAP(
        title = "Classic Back Tap",
        description = "Predefined double/triple back tap with Low/Medium/High sensitivity"
    ),
    CUSTOM_GESTURES(
        title = "Custom Recorded Gestures",
        description = "Detect your own recorded motion patterns with false-flag learning"
    )
}
