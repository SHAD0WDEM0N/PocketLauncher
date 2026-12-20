package com.example.pocketlauncher.library

import java.util.Locale

/** PSP titles in PARAM.SFO may be abbreviated. Redump serials identify the actual disc release. */
object PspCatalog {
    fun serial(value:String):String=value.trim().replace("-","").uppercase(Locale.ROOT)
        .takeIf{it.matches(Regex("[A-Z]{4}[0-9]{5}"))}.orEmpty()

    fun index(records:List<DatRecord>):Map<String,List<DatRecord>> =
        records.groupBy{serial(it.serial)}.filterKeys{it.isNotBlank()}

    /** Never guess between unrelated titles that happen to share a serial. */
    fun match(index:Map<String,List<DatRecord>>,discId:String,filename:String,header:String,region:String):DatRecord? {
        val candidates=index[serial(discId)].orEmpty()
        if(candidates.isEmpty())return null
        val regional=candidates.filter{region.isNotBlank()&&it.region.equals(region,true)}.ifEmpty{candidates}
        val exact=regional.firstOrNull{it.name.equals(filename.substringBeforeLast('.'),true)}
        if(exact!=null)return exact
        val titleGroups=regional.groupBy{ScraperMatching.normalized(it.name)}
        val group=if(titleGroups.size==1)titleGroups.values.first() else {
            val wanted=listOf(filename,header).map(ScraperMatching::normalized).filter{it.isNotBlank()}
            titleGroups.filterKeys{it in wanted}.values.singleOrNull()?:return null
        }
        // Prefer the unversioned canonical cover name when a disc has multiple revisions.
        return group.sortedWith(compareBy<DatRecord>{it.name.length}.thenBy{it.name}).firstOrNull()
    }
}
