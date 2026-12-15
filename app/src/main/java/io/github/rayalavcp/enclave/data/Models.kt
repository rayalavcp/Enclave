package io.github.rayalavcp.enclave.data

import android.content.ComponentName
import android.os.UserHandle

enum class ProfileKind { PERSONAL, WORK, OTHER }

data class Profile(
    val user: UserHandle,
    val kind: ProfileKind,
    /** True when the profile is paused (work apps off). */
    val paused: Boolean,
)

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val profileKind: ProfileKind,
    /** UserManager serial number of [user]; stays the same across reboots, so it can be saved. */
    val userSerial: Long,
) {
    /** Stable, saveable key: the same app can exist in several profiles. */
    val key: String get() = "${component.flattenToString()}|$userSerial"
}
