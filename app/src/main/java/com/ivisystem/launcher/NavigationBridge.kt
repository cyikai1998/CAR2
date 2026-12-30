package com.ivisystem.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object NavigationBridge {

    fun launchApp(context: Context, packageName: String, splitScreenHint: Boolean = false) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent == null) {
            Toast.makeText(context, "車機尚未安裝套件：$packageName", Toast.LENGTH_SHORT).show()
            return
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (splitScreenHint && BuildConfig.ENABLE_SPLIT_SCREEN) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        }
        context.startActivity(launchIntent)
    }

    fun openGoogleMapsNavigation(context: Context, query: String? = null) {
        val uri = if (query.isNullOrBlank()) {
            Uri.parse("google.navigation:q=&mode=d")
        } else {
            Uri.parse("google.navigation:q=${Uri.encode(query)}&mode=d")
        }
        val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(BuildConfig.MAPS_PKG)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        } else {
            launchApp(context, BuildConfig.MAPS_PKG, splitScreenHint = true)
        }
    }

    fun openSpeedCamera(context: Context) {
        launchApp(context, BuildConfig.SPEEDCAM_PKG, splitScreenHint = true)
    }
}
