/**
 * What the Android app is built with when development has no usable google-services.json, as on CI without secrets:
 * the google-services plugin fails without one. No sign-in works; `demo-` projects exist only in the emulators.
 */
internal fun placeholderGoogleServices(applicationId: String): String =
    """
    {
      "project_info": {"project_number": "1", "project_id": "demo-gradingscale"},
      "client": [
        {
          "client_info": {
            "mobilesdk_app_id": "1:1:android:1",
            "android_client_info": {"package_name": "$applicationId"}
          },
          "api_key": [{"current_key": "demo-key"}]
        }
      ],
      "configuration_version": "1"
    }
    """.trimIndent()
