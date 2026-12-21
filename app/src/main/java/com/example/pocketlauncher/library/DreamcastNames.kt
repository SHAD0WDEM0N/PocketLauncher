package com.example.pocketlauncher.library

import java.util.Locale

/** Parse display metadata only; never change the source filename, launch plan or content identity. */
object DreamcastNames {
    data class Info(val title:String,val region:String)
    private val suffix=Regex("""(?i)\.(gdi|chd|cdi)$""")
    private val tags=Regex("""\(([^()]*)\)|\[([^\[\]]*)\]""")
    private val endTag=Regex("""\s*(?:\(([^()]*)\)|\[([^\[\]]*)\])\s*$""")
    private val revision=Regex("""(?i)\s+v(?:er(?:sion)?\.?\s*)?\d+(?:\.\d+){1,3}(?=\s*(?:\(|\[|$))""")
    private val onlyTags=Regex("""(?:\s*(?:\([^()]*\)|\[[^\[\]]*\]))*\s*""")
    private val disc=Regex("""(?i)(?:disc|disk|cd)\s*\d+(?:\s*(?:of|/)\s*\d+)?""")
    private val regionTags=mapOf(
        "us" to "USA","usa" to "USA","u" to "USA","north america" to "USA","ntsc-u" to "USA",
        "j" to "Japan","jp" to "Japan","jpn" to "Japan","japan" to "Japan","ntsc-j" to "Japan",
        "e" to "Europe","eu" to "Europe","eur" to "Europe","europe" to "Europe",
        "uk" to "UK","australia" to "Australia","world" to "World","korea" to "Korea",
        "germany" to "Germany","france" to "France","spain" to "Spain","italy" to "Italy")
    private fun tag(match:MatchResult)=match.groupValues[1].ifBlank{match.groupValues[2]}.trim()
    private fun regions(value:String)=value.split(',','/').mapNotNull{regionTags[it.trim().lowercase(Locale.ROOT)]}
    private fun metadata(value:String):Boolean{
        val tag=value.trim()
        return tag.lowercase(Locale.ROOT) in setOf("ntsc","pal","ntsc-u","ntsc-j","!","good","verified")||
            (tag.isNotBlank()&&tag.split(',','/').all{it.trim().lowercase(Locale.ROOT) in regionTags})||
            Regex("""(?i)(?:m\d+|(?:en|ja|fr|de|es|it|pt|nl|sv|ko|zh)(?:\s*,\s*(?:en|ja|fr|de|es|it|pt|nl|sv|ko|zh))*|v\d+(?:\.\d+)+|rev(?:ision)?\.?\s*[a-z0-9]+|[aobfht]\d*|t[+-].*)""").matches(tag)
    }
    fun parse(filename:String):Info{
        val stem=filename.replace(suffix,"").trim()
        val allTags=tags.findAll(stem).map(::tag).toList()
        val region=allTags.flatMap(::regions).distinct().singleOrNull().orEmpty()
        var title=stem
        // GoodDumps frequently concatenate version + publisher + TV standard + country.
        // Strip that entire suffix only when nothing but bracketed fields follows the version.
        revision.findAll(stem).lastOrNull{onlyTags.matches(stem.substring(it.range.last+1))}?.let{
            title=stem.substring(0,it.range.first).trim()
        }
        while(true){
            val last=endTag.find(title)?:break
            val value=tag(last)
            if(!metadata(value))break
            title=title.substring(0,last.range.first).trim()
        }
        // Multi-disc releases must stay distinguishable in the collection.
        val discTag=allTags.firstOrNull{disc.matches(it)}
        if(discTag!=null&&!tags.findAll(title).any{disc.matches(tag(it))})
            title+=" ("+discTag+")"
        return Info(title.replace(Regex("""\s+""")," ").trim().ifBlank{stem.ifBlank{filename}},region)
    }
}
