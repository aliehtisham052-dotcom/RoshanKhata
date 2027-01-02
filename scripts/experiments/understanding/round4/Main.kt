import com.innovation313.roshankhata.data.*
import java.io.File
fun main(a: Array<String>) {
    val m = MeaningModel.load(File(a[0]).inputStream()); val none = a.getOrNull(3) == "raw"
    File(a[2]).printWriter().use { o -> for (l in File(a[1]).readLines()) { val p = l.split("\t")
        val t = HashMap<String, MutableList<String>>(); if (!none) for (x in p[5].split(" ; ")) { val i = x.indexOf(':'); if (i > 0) t.getOrPut(x.substring(0, i).trim()) { ArrayList() } += x.substring(i + 1).trim() }
        val r = MeaningReader(m, ShopNames(t["person"].orEmpty(), t["goods"].orEmpty(), t["company"].orEmpty(), t["village"].orEmpty(), emptyList())).read(p[1], p[2], p[3], p[4])
        o.println(p[0] + "\t" + r.act + "\t" + r.tone + "\t" + r.reads.joinToString("\t") { q -> with(q.meaning) { "${q.p};$door;$about;$want;$pick;$side;${if (not) "yes" else "no"};$card" } }) } }
    m.close()
}
