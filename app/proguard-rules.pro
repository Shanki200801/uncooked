# R8 keeps what the manifest and resources name (the activity and the service) through rules that the Android
# Gradle plugin generates, and nothing here is reached by reflection. This only shortens class names further.
-repackageclasses

# So that a stack trace someone sends can be read.
-keepattributes SourceFile,LineNumberTable
