#!/bin/sh
# Xcode build phase "Copy Firebase File" (#374): puts the GoogleService-Info.plist of this environment into the app.
# Not a resource of the project, which would put the production file into every build.
set -eu

target="$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH/GoogleService-Info.plist"
case "$GRADINGSCALE_ENV" in
    production) source="$SRCROOT/iosApp/GoogleService-Info.plist" ;;
    development) source="${GRADINGSCALE_CONFIG_DIR:-$HOME/.config/gradingscale2}/development/GoogleService-Info.plist" ;;
    *) echo "error: GRADINGSCALE_ENV must be development or production"; exit 1 ;;
esac

if [ ! -f "$source" ]; then
    echo "error: $source is missing"
    exit 1
fi
mkdir -p "$(dirname "$target")"
cp "$source" "$target"

# DATABASE_URL is the default database, which is production.
if [ "$GRADINGSCALE_ENV" = development ]; then
    /usr/libexec/PlistBuddy -c "Delete :DATABASE_URL" "$target" 2>/dev/null || true
    if grep -aq DATABASE_URL "$target"; then
        rm "$target"
        echo "error: DATABASE_URL could not be removed from GoogleService-Info.plist"
        exit 1
    fi
fi
