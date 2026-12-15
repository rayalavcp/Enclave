package io.github.rayalavcp.enclave.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.core.content.res.ResourcesCompat
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPackInfo(val packageName: String, val label: String)

/**
 * Third-party icon packs in the common "appfilter.xml" format (used by packs made for
 * Nova, ADW and most other launchers). Apps the pack doesn't cover keep their own icon.
 */
class IconPack private constructor(
    private val res: Resources,
    private val pkg: String,
    private val map: Map<String, String>,
) {
    @SuppressLint("DiscouragedApi") // icon packs are only addressable by resource name
    fun drawable(component: ComponentName): Drawable? {
        val name = map[component.flattenToString()] ?: map[component.flattenToShortString()] ?: return null
        val id = res.getIdentifier(name, "drawable", pkg).takeIf { it != 0 }
            ?: res.getIdentifier(name, "mipmap", pkg).takeIf { it != 0 }
            ?: return null
        return runCatching { ResourcesCompat.getDrawable(res, id, null) }.getOrNull()
    }

    companion object {
        private val ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme")

        fun installed(context: Context): List<IconPackInfo> {
            val pm = context.packageManager
            return ACTIONS.flatMap { pm.queryIntentActivities(Intent(it), 0) }
                .distinctBy { it.activityInfo.packageName }
                .map { IconPackInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .sortedBy { it.label.lowercase() }
        }

        @SuppressLint("DiscouragedApi")
        /** Big packs have ~10,000 entries; anything far beyond that is not a real pack. */
        private const val MAX_ITEMS = 50_000

        @SuppressLint("DiscouragedApi") // an icon pack is another app: its resources can only be found by name
        fun load(context: Context, pkg: String): IconPack? = runCatching {
            val res = context.packageManager.getResourcesForApplication(pkg)
            val xmlId = res.getIdentifier("appfilter", "xml", pkg)
            val stream = if (xmlId == 0) res.assets.open("appfilter.xml") else null
            val parser: XmlPullParser = if (xmlId != 0) {
                res.getXml(xmlId)
            } else {
                XmlPullParserFactory.newInstance().newPullParser().apply { setInput(stream, "UTF-8") }
            }
            val map = HashMap<String, String>()
            try { while (parser.next() != XmlPullParser.END_DOCUMENT && map.size < MAX_ITEMS) {
                if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
                val comp = parser.getAttributeValue(null, "component") ?: continue
                val drawable = parser.getAttributeValue(null, "drawable") ?: continue
                // "ComponentInfo{com.app/com.app.Main}" → "com.app/com.app.Main"
                val flat = comp.removePrefix("ComponentInfo{").removeSuffix("}")
                ComponentName.unflattenFromString(flat)?.let { map[it.flattenToString()] = drawable }
            } } finally {
                (parser as? android.content.res.XmlResourceParser)?.close()
                stream?.close()
            }
            IconPack(res, pkg, map)
        }.getOrNull()
    }
}
