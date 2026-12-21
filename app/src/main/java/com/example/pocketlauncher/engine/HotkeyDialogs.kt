package com.example.pocketlauncher.engine

import android.app.Activity
import android.app.AlertDialog
import com.example.pocketlauncher.theme.AppearancePreferences
import android.widget.Toast

class HotkeyDialogs(private val activity:Activity){
    private val systems=CoreRegistry.systems
    private fun builder()=AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity))
    fun show(){
        val rows=listOf("Global default")+CoreRegistry.names.zip(systems).map{(name,system)->
            name+(if(HotkeyPreferences(activity,system).hasOverride())" • Custom" else " • Global")
        }
        builder().setTitle("Quick menu shortcut")
            .setItems(rows.toTypedArray()){_,i->platform(if(i==0)HotkeyPreferences.GLOBAL else systems[i-1])}
            .setNegativeButton("Back",null).show()
    }
    private fun notice(text:String){Toast.makeText(activity,text,Toast.LENGTH_LONG).show()}
    private fun platform(system:String){
        val prefs=HotkeyPreferences(activity,system)
        val title=if(prefs.isGlobal)"Global default" else system
        val rows=mutableListOf("Open quick menu  •  "+Hotkeys.label(prefs.mask()),
            "Hold time  •  "+prefs.delay()+" ms",
            if(prefs.isGlobal)"Restore factory default" else "Use global shortcut")
        if(prefs.isGlobal)rows.add("Apply global shortcut to all systems")
        builder().setTitle("Quick menu • "+title)
            .setItems(rows.toTypedArray()){_,i->when(i){
                0->edit(system,prefs)
                1->builder().setTitle("Hold time • "+title)
                    .setSingleChoiceItems(Hotkeys.delays.map{"$it ms"}.toTypedArray(),Hotkeys.delays.indexOf(prefs.delay())){dialog,j->
                        prefs.setDelay(Hotkeys.delays[j]);dialog.dismiss();platform(system)
                    }.setNegativeButton("Cancel"){_,_->platform(system)}.show()
                2->builder().setTitle(if(prefs.isGlobal)"Restore factory default?" else "Use global shortcut?")
                    .setMessage(if(prefs.isGlobal)"Restore "+Hotkeys.label(Hotkeys.DEFAULT_MENU)+", held for "+Hotkeys.DEFAULT_DELAY+" ms. Custom systems are unchanged."
                        else "Remove this system's custom shortcut and hold time so it follows the global default.")
                    .setNegativeButton("Cancel"){_,_->platform(system)}
                    .setPositiveButton(if(prefs.isGlobal)"Reset" else "Use global"){_,_->prefs.reset();platform(system)}.show()
                3->builder().setTitle("Apply global to all systems?")
                    .setMessage("All systems will use "+Hotkeys.label(prefs.mask())+" held for "+prefs.delay()+" ms. Existing per-system shortcuts and hold times will be removed.")
                    .setNegativeButton("Cancel"){_,_->platform(system)}
                    .setPositiveButton("Apply to all"){_,_->systems.forEach{HotkeyPreferences(activity,it).reset()};platform(system)}.show()
            }}.setNegativeButton("Back"){_,_->show()}.show()
    }
    private fun edit(system:String,prefs:HotkeyPreferences){
        val chosen=BooleanArray(Hotkeys.buttons.size){prefs.mask() and (1 shl it)!=0}
        val dialog=builder().setTitle("Open quick menu • "+(if(prefs.isGlobal)"Global default" else system))
            .setMultiChoiceItems(Hotkeys.buttons.toTypedArray(),chosen){_,i,checked->chosen[i]=checked}
            .setPositiveButton("Save",null)
            .setNeutralButton("Disable",null)
            .setNegativeButton("Cancel"){_,_->platform(system)}.create()
        dialog.show()
        fun save(mask:Int){
            val error=prefs.set(mask)
            if(error!=null)notice(error) else{dialog.dismiss();platform(system)}
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            var mask=0
            chosen.forEachIndexed{i,checked->if(checked)mask=mask or (1 shl i)}
            save(mask)
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{save(0)}
    }
}
