package com.example.pocketlauncher.library

import java.util.Locale

object ArtworkMatch {
    private fun name(s:String)=s.removeSuffix(".png").replace(Regex("""(?i)\.(gb|gbc|gba|nes|sfc|smc|md|gen|bin|smd|sms|gg|cue|gdi|cdi|chd|pbp|m3u|iso|cso|z64|v64|n64|gcm|rvz|wia|ciso|pce|ngp|ngc|ws|wsc|nds)$"""),"")
    private fun sanitized(s:String)=name(s).map{if(it.code in listOf(38,42,47,58,96,60,62,63,92,124)) '_' else it}.joinToString("")
    private fun normalized(s:String)=ScraperMatching.normalized(name(s))
    /** Exact, region-preserving filenames are safe to try without a remote index. */
    fun exactCandidates(filename:String,canonical:String,title:String):List<String> =
        listOf(canonical,filename,title).filter{it.isNotBlank()}.map{sanitized(it)+".png"}.distinct()
    /** Some Libretro covers are Git links: the raw server returns the target file name as text. */
    fun linkTarget(bytes:ByteArray):String? {
        if(bytes.size !in 5..512)return null
        val text=bytes.toString(Charsets.UTF_8)
        return text.takeIf{it.endsWith(".png")&&!it.contains('/')&&!it.contains('\\')&&it.none(Char::isISOControl)}
    }
    /** Release names to try directly when the plain name misses, so a cover does not depend on
     * the rate-limited index. Handles dump tags like "(U) [!]" and a leading "The". */
    fun regionalCandidates(filename:String,title:String,region:String):List<String> {
        val bases=listOf(name(filename),title).map{it.replace(Regex("""\s*(\([^()]*\)|\[[^\[\]]*])"""),"").trim()}
            .filter{it.isNotBlank()}.flatMap{base->
                val article=Regex("""^(The|A|An) (.+?)( - .+)?$""").find(base)
                if(article==null)listOf(base) else listOf(base,article.groupValues[2]+", "+article.groupValues[1]+article.groupValues[3])
            }.distinct()
        val regions=(listOf(region,"USA","World","USA, Europe","Europe","Japan")).filter{it.isNotBlank()}.distinct()
        return regions.flatMap{r->bases.map{sanitized(it+" ("+r+")")+".png"}}.distinct()
    }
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
    /** Prefer the region from the original Dreamcast disc name, but never a prefix or fuzzy title match. */
    fun dreamcastCandidates(filename:String,canonical:String,title:String,region:String):List<String>{
        val parsed=DreamcastNames.parse(filename)
        val cleanTitle=title.ifBlank{parsed.title}
        val preferredRegion=region.ifBlank{parsed.region}
        val regional=if(preferredRegion.isBlank())"" else "$cleanTitle ($preferredRegion)"
        return exactCandidates("",canonical,regional)+exactCandidates("",cleanTitle,parsed.title)
    }
    fun chooseDreamcast(names:List<String>,filename:String,canonical:String,title:String,region:String):String?{
        for(candidate in dreamcastCandidates(filename,canonical,title,region))
            names.firstOrNull{it.equals(candidate,true)}?.let{return it}
        val parsed=DreamcastNames.parse(filename)
        val wanted=listOf(canonical,title,parsed.title).map(::normalized).filter{it.isNotBlank()}.toSet()
        val matches=names.filter{normalized(it) in wanted}
        val preferredRegion=region.ifBlank{parsed.region}
        val regional=if(preferredRegion.isBlank())matches else matches.filter{
            DreamcastNames.parse(it.removeSuffix(".png")).region.equals(preferredRegion,true)
        }
        return regional.singleOrNull()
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
        // Betas and demos share the region tag; prefer the finished release over giving up.
        if(regions.isNotEmpty())return regional.singleOrNull()?:preferredRelease(regional)
        return preferredRelease(matches)
    }
    /** A file name with no region matches every regional release of the same title. Pick a
     * finished release (USA, then World, Europe, Japan) instead of showing no cover. */
    private fun preferredRelease(matches:List<String>):String? {
        val released=matches.filterNot{Regex("""(?i)\((beta|proto|demo|sample)[^)]*\)""").containsMatchIn(it)}
        for(region in listOf("usa","world","europe","japan")){
            val tag=Regex("""(?i)\((?:[^)]*, )?"""+region+"""(?:, [^)]*)?\)""")
            released.filter{tag.containsMatchIn(it)}.minWithOrNull(compareBy<String>{it.length}.thenBy{it})?.let{return it}
        }
        return null
    }
}
