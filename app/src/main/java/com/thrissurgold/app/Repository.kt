package com.thrissurgold.app

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Repository {
    fun parse(json: String): Snapshot {
        val o = JSONObject(json)
        val arr = o.getJSONArray("history")
        val pts = ArrayList<Point>(arr.length())
        for (i in 0 until arr.length()) {
            val p = arr.getJSONObject(i)
            pts.add(Point(p.getString("d"), p.getDouble("usd"), p.getDouble("fx"), p.getDouble("r24"), p.getDouble("r916"),
                open = p.optDouble("o", p.getDouble("r24")), high = p.optDouble("h", p.getDouble("r24")), low = p.optDouble("l", p.getDouble("r24"))))
        }
        return Snapshot(
            updated = o.getString("updated"),
            usdOz = o.getDouble("usd_oz"),
            usdInr = o.getDouble("usd_inr"),
            factor = o.getDouble("factor"),
            calibratedOn = if (o.isNull("calibrated_on")) null else o.getString("calibrated_on"),
            history = pts,
        )
    }

    fun download(url: String): String {
        val c = URL("$url?t=${System.currentTimeMillis() / 60000}").openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    fun readCache(dir: File): String? = File(dir, "prices.json").takeIf { it.exists() }?.readText()
    fun writeCache(dir: File, json: String) = File(dir, "prices.json").writeText(json)
}
