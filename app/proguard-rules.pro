# Accessibility service, Quick Settings tile, receiver and activity are referenced from the
# manifest, which R8 already keeps. Nothing in Enclave uses reflection on its own classes.
# Keep line numbers so crash reports in Play Console point at the right code.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
