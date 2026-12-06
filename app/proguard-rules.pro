# Release builds are not minified (see app/build.gradle.kts), so no special rules are required.
# If you enable minification later, keep every class that the manifest refers to:
-keep class com.volumewake.app.service.** { *; }
-keep class com.volumewake.app.tile.** { *; }
-keep class com.volumewake.app.widget.** { *; }
