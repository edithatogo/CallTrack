# SPDX-License-Identifier: Apache-2.0
# Protobuf Lite discovers generated fields by name when building its schema.
-keepclassmembers,allowoptimization class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}
