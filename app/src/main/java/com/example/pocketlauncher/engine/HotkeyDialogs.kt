package com.example.pocketlauncher.engine

import android.app.Activity
import android.app.AlertDialog
import android.widget.Toast

class HotkeyDialogs(private val activity:Activity){
    private val systems=arrayOf("GB","GBC","GBA")
    fun show(){
        AlertDialog.Builder(activity).setTitle("Hotkeys • Choose platform")
            .setItems(arrayOf("Game Boy","Game Boy Color","Game Boy Advance")){_,i->platform(systems[i])}
            .setNegativeButton("Back",null).show()
    }
    private fun notice(text:String){Toast.makeText(activity,text,Toast.LENGTH_LONG).show()}
    private fun platform(system:String){
        val prefs=HotkeyPreferences(activity,system)
        val actions=HotkeyAction.entries
        val rows=actions.map{it.label+": "+Hotkeys.label(prefs.mask(it))}+listOf(
            "Hold time: "+prefs.delay()+" ms",
            "L1 + R1 + Start fallback: "+if(prefs.fallback())"On" else "Off",
            "Reset "+system+" hotkeys")
        AlertDialog.Builder(activity).setTitle("Hotkeys • "+system)
            .setItems(rows.toTypedArray()){_,i->
                when(i){
                    in actions.indices->edit(system,prefs,actions[i])
                    actions.size->AlertDialog.Builder(activity).setTitle("Activation delay")
                        .setSingleChoiceItems(Hotkeys.delays.map{"$it ms"}.toTypedArray(),Hotkeys.delays.indexOf(prefs.delay())){dialog,j->
                            prefs.setDelay(Hotkeys.delays[j]);dialog.dismiss();platform(system)
                        }.setNegativeButton("Cancel"){_,_->platform(system)}.show()
                    actions.size+1->{prefs.toggleFallback()?.let{notice(it)};platform(system)}
                    else->AlertDialog.Builder(activity).setTitle("Reset hotkeys for "+system+"?")
                        .setMessage("Left + B, 750 ms. Other hotkeys unassigned.")
                        .setNegativeButton("Cancel"){_,_->platform(system)}
                        .setPositiveButton("Reset"){_,_->prefs.reset();platform(system)}.show()
                }
            }.setNegativeButton("Back"){_,_->show()}.show()
    }
    private fun edit(system:String,prefs:HotkeyPreferences,action:HotkeyAction){
        val chosen=BooleanArray(Hotkeys.buttons.size){prefs.mask(action) and (1 shl it)!=0}
        val dialog=AlertDialog.Builder(activity).setTitle(action.label+" • "+system)
            .setMultiChoiceItems(Hotkeys.buttons.toTypedArray(),chosen){_,i,checked->chosen[i]=checked}
            .setPositiveButton("Save",null)
            .setNeutralButton("Unassign",null)
            .setNegativeButton("Cancel"){_,_->platform(system)}.create()
        dialog.show()
        fun save(mask:Int){
            val error=prefs.set(action,mask)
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
