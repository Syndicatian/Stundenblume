package com.syndicatian.stundenblume.engine

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppIconVariant {
    /** Default glowing lotus icon when at least one block is active. */
    FLOWER,

    /** Cigar icon shown whenever nothing is actively blocked. */
    CIGAR
}

/**
 * Dynamically swaps the launcher icon between [AppIconVariant.FLOWER] and [AppIconVariant.CIGAR]
 * using manifest <activity-alias> components.
 *
 * Idempotent: skips PackageManager calls if the desired alias is already active.
 */
object AppIconController {

    private const val FLOWER_ALIAS = "com.syndicatian.stundenblume.ui.LauncherFlowerAlias"
    private const val CIGAR_ALIAS = "com.syndicatian.stundenblume.ui.LauncherCigarAlias"

    fun currentVariant(context: Context): AppIconVariant {
        val pm = context.packageManager
        val cigarComponent = ComponentName(context.packageName, CIGAR_ALIAS)
        val cigarState = pm.getComponentEnabledSetting(cigarComponent)
        return if (cigarState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            AppIconVariant.CIGAR
        } else {
            AppIconVariant.FLOWER
        }
    }

    /**
     * Switches the launcher icon to [AppIconVariant.CIGAR] when [nothingBlocked] is true,
     * or back to [AppIconVariant.FLOWER] when blocking is active.
     *
     * Enables the new alias BEFORE disabling the old alias with DONT_KILL_APP so the launcher
     * never sees zero enabled entry points.
     */
    fun syncIcon(context: Context, nothingBlocked: Boolean): AppIconVariant {
        val target = if (nothingBlocked) AppIconVariant.CIGAR else AppIconVariant.FLOWER
        if (currentVariant(context) == target) {
            return target
        }

        val pm = context.packageManager
        val flowerComponent = ComponentName(context.packageName, FLOWER_ALIAS)
        val cigarComponent = ComponentName(context.packageName, CIGAR_ALIAS)

        val toEnable = if (target == AppIconVariant.CIGAR) cigarComponent else flowerComponent
        val toDisable = if (target == AppIconVariant.CIGAR) flowerComponent else cigarComponent

        pm.setComponentEnabledSetting(
            toEnable,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            toDisable,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        return target
    }
}
