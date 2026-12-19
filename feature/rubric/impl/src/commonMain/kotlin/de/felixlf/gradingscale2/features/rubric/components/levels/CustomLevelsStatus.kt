package de.felixlf.gradingscale2.features.rubric.components.levels

/** Footer status of the custom-levels card; everything but [Ready] keeps Next disabled. */
internal enum class CustomLevelsStatus {
    Ready,
    NoLevels,
    OneLevel,
    HasErrors,
}
