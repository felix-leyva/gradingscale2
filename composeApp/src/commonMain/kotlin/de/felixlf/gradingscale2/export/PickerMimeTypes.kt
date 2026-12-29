package de.felixlf.gradingscale2.export

/**
 * The MIME types for an Android "Save as" dialog. It greys out an existing file of another type and makes a second one
 * beside it, and a device may type an extension differently from us ("text/comma-separated-values" for ".csv"). The
 * first is the device's own and types a new document; [requested] stays for providers which store it.
 */
internal fun pickerMimeTypes(
    fileName: String,
    requested: String,
    typeOfExtension: (String) -> String?,
): List<String> {
    val deviceType = typeOfExtension(fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase())
    return listOfNotNull(deviceType, requested).distinct()
}
