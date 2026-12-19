package com.example.pocketlauncher.engine

import android.app.Activity
import android.app.AlertDialog
import com.example.pocketlauncher.theme.AppearancePreferences
import android.widget.Toast
import com.example.pocketlauncher.R

class HotkeyDialogs(private val activity:Activity){
    private val systems=CoreRegistry.systems
    private fun builder()=AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity))
    fun show(){
        builder().setTitle("Quick menu shortcut")
            .setItems(CoreRegistry.names.toTypedArray()){_,i->platform(systems[i])}
            .setNegativeButton("Back",null).show()
    }
    private fun notice(text:String){Toast.makeText(activity,text,Toast.LENGTH_LONG).show()}
    private fun platform(system:String){
        val prefs=HotkeyPreferences(activity,system)
        val rows=arrayOf("Open quick menu  •  "+Hotkeys.label(prefs.mask()),
            "Hold time  •  "+prefs.delay()+" ms",
            "Restore default shortcut")
        builder().setTitle("Quick menu • "+system)
            .setItems(rows){_,i->when(i){
                0->edit(system,prefs)
                1->builder().setTitle("Hold time • "+system)
                    .setSingleChoiceItems(Hotkeys.delays.map{"$it ms"}.toTypedArray(),Hotkeys.delays.indexOf(prefs.delay())){dialog,j->
                        prefs.setDelay(Hotkeys.delays[j]);dialog.dismiss();platform(system)
                    }.setNegativeButton("Cancel"){_,_->platform(system)}.show()
                else->builder().setTitle("Restore default shortcut?")
                    .setMessage("D-pad Left + B, held for 750 ms.")
                    .setNegativeButton("Cancel"){_,_->platform(system)}
                    .setPositiveButton("Reset"){_,_->prefs.reset();platform(system)}.show()
            }}.setNegativeButton("Back"){_,_->show()}.show()
    }
    private fun edit(system:String,prefs:HotkeyPreferences){
        val chosen=BooleanArray(Hotkeys.buttons.size){prefs.mask() and (1 shl it)!=0}
        val dialog=builder().setTitle("Open quick menu • "+system)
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
