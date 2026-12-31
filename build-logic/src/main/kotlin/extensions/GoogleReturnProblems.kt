import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

/** The class is in `:data:authFirebase`, which this build does not know. */
private const val RETURN_ACTIVITY = "de.felixlf.gradingscale2.account.GoogleReturnActivity"

/**
 * What is wrong with the Activity which takes Google's answer (#279) in this merged manifest. Any web page can start it, so
 * a build without accounts must have it switched off; one with accounts could not finish a sign-in without it.
 */
internal fun googleReturnProblems(mergedManifest: File, hasAccountFeatures: Boolean): List<String> {
    val declared = activitiesOf(mergedManifest).filter { it.getAttributeNS(ANDROID_NAMESPACE, "name") == RETURN_ACTIVITY }
    val activity = declared.singleOrNull() ?: return listOf("$RETURN_ACTIVITY is there ${declared.size} times, must be once")
    val enabled = activity.getAttributeNS(ANDROID_NAMESPACE, "enabled")
    return listOfNotNull(
        "android:enabled is \"$enabled\", must be \"$hasAccountFeatures\"".takeIf { enabled != hasAccountFeatures.toString() },
    )
}

private fun activitiesOf(manifest: File): List<Element> {
    val nodes = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(manifest)
        .getElementsByTagName("activity")
    return (0 until nodes.length).map { nodes.item(it) as Element }
}
