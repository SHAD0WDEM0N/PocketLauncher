package com.example.pocketlauncher.library

import java.util.Locale

object ArtworkMatch {
    private fun name(s:String)=s.removeSuffix(".png").replace(Regex("""(?i)\.(gb|gbc|gba|nes|sfc|smc|md|gen|bin|smd|sms|gg|cue|chd|pbp|m3u|iso|cso)$"""),"")
    private fun sanitized(s:String)=name(s).map{if(it.code in listOf(38,42,47,58,96,60,62,63,92,124)) '_' else it}.joinToString("")
    private fun normalized(s:String)=ScraperMatching.normalized(name(s))
    /** Exact, region-preserving filenames are safe to try without a remote index. */
    fun exactCandidates(filename:String,canonical:String,title:String):List<String> =
        listOf(canonical,filename,title).filter{it.isNotBlank()}.map{sanitized(it)+".png"}.distinct()
    /** A confirmed PSP serial supplies the canonical name; allow same-title regional revisions,
     * but not prefix/fuzzy matches or unrelated games. */
    fun choosePsp(names:List<String>,filename:String,canonical:String,title:String,region:String):String? {
        val candidates=if(canonical.isNotBlank())listOf(canonical) else listOf(filename,title)
        val wanted=candidates.map(::normalized).filter{it.isNotBlank()}.toSet()
        val matches=names.filter{normalized(it) in wanted}
        val regional=if(region.isBlank())matches else matches.filter{entry->
            Regex("""\(([^()]*)\)""").findAll(entry).any{tag->
                tag.groupValues[1].split(',','/').any{it.trim().equals(region,true)}
            }
        }
        for(candidate in exactCandidates(if(canonical.isBlank())filename else "",canonical,if(canonical.isBlank())title else "")){
            regional.firstOrNull{it.equals(candidate,true)}?.let{return it}
        }
        if(regional.size==1)return regional.first()
        if(region.isNotBlank()&&regional.map(::normalized).distinct().size==1)
            return regional.sortedWith(compareBy<String>{it.length}.thenBy{it}).firstOrNull()
        return null
    }
    fun choose(names:List<String>,filename:String,canonical:String,title:String,region:String):String?{
        val queries=listOf(canonical,filename,title).filter{it.isNotBlank()}
        for(candidate in exactCandidates(filename,canonical,title)){
            names.firstOrNull{it.equals(candidate,true)}?.let{return it}
        }
        val wanted=queries.map{normalized(it)}.filter{it.isNotBlank()}.toSet()
        val matches=names.filter{normalized(it) in wanted}
        if(matches.size==1)return matches.first()
        if(matches.isEmpty())return null
        val tags=Regex("""\(([^()]*)\)""").findAll(canonical+" "+filename).map{it.groupValues[1]}.toList()
        val regions=(listOf(region)+tags).flatMap{it.split(',', '/')}.map{it.trim().lowercase(Locale.ROOT)}.filter{it in setOf("usa","europe","japan","world","australia","korea","china","brazil","germany","france","spain","italy")}
        val regional=matches.filter{candidate->regions.any{r->candidate.lowercase(Locale.ROOT).contains("("+r+")")||candidate.lowercase(Locale.ROOT).contains("("+r+",")||candidate.lowercase(Locale.ROOT).contains(", "+r+")")}}
        return regional.singleOrNull()
    }
}
