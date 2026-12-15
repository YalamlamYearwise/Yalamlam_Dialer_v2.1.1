package com.example.securedialer.ip

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build

data class IpCallPlan(
    val intents: List<Intent>,
    val copyNumber: Boolean,
    val toast: String? = null,
    val useNewTask: Boolean = false,
    val warmUpIntent: Intent? = null,
)

class IpCallPlacer(context: Context) {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val repository = IpAppRepository(appContext)

    fun plan(app: IpApp, number: IpNumberFormatter.Formatted): IpCallPlan {
        if (!SAFE_NUMBER.matches(number.value)) return IpCallPlan(emptyList(), copyNumber = false)
        if (!repository.isInstalled(app)) return IpCallPlan(storeIntents(app), copyNumber = false, useNewTask = true)

        val launch = pm.getLaunchIntentForPackage(app.packageName)

        val localOrRaw = if (number.value.startsWith("+8801") && number.value.length == 14) {
            "0" + number.value.drop(4)
        } else {
            number.value
        }

        return when (app) {
            IpApp.WHATSAPP -> IpCallPlan(
                intents = listOfNotNull(whatsApp(app, number), launch),
                copyNumber = false,
            )

            IpApp.ALAAP -> {
                val dialIntents = resolvedDialIntents(app, localOrRaw)
                val firstDialComp = dialIntents.firstOrNull()?.component
                val launchComp = launch?.resolveActivity(pm)
                val warm = if (launch != null && (firstDialComp == null || firstDialComp == launchComp)) launch else null
                IpCallPlan(
                    intents = dialIntents + listOfNotNull(launch),
                    copyNumber = true,
                    useNewTask = false,
                    warmUpIntent = warm,
                )
            }

            IpApp.BRILLIANT -> IpCallPlan(
                intents = resolvedDialIntents(app, localOrRaw) + listOfNotNull(launch),
                copyNumber = true,
                useNewTask = true,
            )

            IpApp.ORBITALK -> IpCallPlan(
                intents = resolvedDialIntents(app, localOrRaw) + listOfNotNull(launch),
                copyNumber = true,
                useNewTask = false,
            )

            IpApp.IMO -> IpCallPlan(
                intents = listOfNotNull(launch),
                copyNumber = true,
                toast = "Number copied! Paste in Imo to call",
            )
        }
    }

    private fun resolvedDialIntents(app: IpApp, dialString: String): List<Intent> {
        val telUri = Uri.parse("tel:$dialString")
        val baseIntents = listOf(
            Intent(Intent.ACTION_DIAL, telUri).setPackage(app.packageName),
            Intent(Intent.ACTION_VIEW, telUri).setPackage(app.packageName),
        )
        val out = ArrayList<Intent>()
        for (base in baseIntents) {
            val matches = queryActivities(base).sortedBy { info ->
                val name = info.activityInfo?.name.orEmpty().lowercase()
                val mode = info.activityInfo?.launchMode ?: ActivityInfo.LAUNCH_MULTIPLE
                val isSplash = "splash" in name
                val isHeavyTask = mode == ActivityInfo.LAUNCH_SINGLE_TASK || mode == ActivityInfo.LAUNCH_SINGLE_INSTANCE
                (if (isSplash) 2 else 0) + (if (isHeavyTask) 1 else 0)
            }
            for (ri in matches) {
                val ai = ri.activityInfo ?: continue
                out += Intent(base).apply {
                    component = ComponentName(ai.packageName, ai.name)
                    putExtra(Intent.EXTRA_PHONE_NUMBER, dialString)
                    putExtra("phone", dialString)
                    putExtra("number", dialString)
                }
            }
        }
        return out
    }

    private fun queryActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }

    private fun whatsApp(app: IpApp, number: IpNumberFormatter.Formatted) =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=${number.digits}"))
            .setPackage(app.packageName)

    private fun storeIntents(app: IpApp): List<Intent> = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${app.packageName}"))
            .setPackage(PLAY_STORE),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${app.packageName}"))
            .addCategory(Intent.CATEGORY_BROWSABLE),
    )

    private companion object {
        const val PLAY_STORE = "com.android.vending"
        val SAFE_NUMBER = Regex("^\\+?[0-9]{1,15}$")
    }
}

object IpCallLauncher {
    fun launchFirst(
        context: Context,
        intents: List<Intent>,
        useNewTask: Boolean = false,
        warmUpIntent: Intent? = null,
    ): Boolean {
        for (raw in intents) {
            val intent = Intent(raw)
            if (context !is Activity || useNewTask) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                intent.flags = intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
            }
            try {
                if (warmUpIntent != null && context is Activity && !useNewTask) {
                    val warm = Intent(warmUpIntent).apply {
                        flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    context.startActivities(arrayOf(warm, intent))
                } else {
                    context.startActivity(intent)
                }
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        return false
    }
}