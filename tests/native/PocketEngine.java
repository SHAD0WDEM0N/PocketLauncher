package com.example.pocketlauncher.engine;

/** Exercises the real JNI implementation on Linux with a deterministic libretro test double. */
public class PocketEngine {
    private native String nativeInit();
    private native void nativeShutdown();
    private native String nativeOpen(String dir,byte[] rom,String core,String path,String saves);
    private native int[] nativeStep(int mask,int lx,int ly,int rx,int ry);
    private native short[] nativeAudio();
    private native long[] nativeStats();
    private native byte[] nativeSaveState();
    private native boolean nativeLoadState(byte[] state);
    private native boolean nativeRestoreMemory(int id,byte[] bytes);
    private native void nativeClose();

    private static void check(boolean condition,String description) {
        if(!condition)throw new AssertionError(description);
    }
    private void open() {
        String error=nativeOpen(".",new byte[]{1},"mgba","",".");
        check(error.isEmpty(),"Open failed or mGBA border option not OFF: "+error);
    }
    private int step() {
        int[] frame=nativeStep(0,0,0,0,0);
        check(frame!=null&&frame.length==3,"Expected one rendered pixel");
        return frame[2]&255;
    }
    private void testPixelFormats(){
        final int[] expected={3,2,0xffff0000,0xff00ff00,0xff0000ff,0xffffffff,0xff000000,0xffffff00};
        for(String core:new String[]{"mgba","fceumm","bsnesmercury","blastem","gearsystem","pcsx"}){
            for(byte format=2;format<=4;format++){
                String error=nativeOpen(".",new byte[]{format},core,core.equals("gearsystem")?"game.gg":"",".");
                check(error.isEmpty(),"Pixel fixture could not open "+core+": "+error);
                check(java.util.Arrays.equals(expected,nativeStep(0,0,0,0,0)),core+" pixel format "+format+" / padded pitch");
                check(java.util.Arrays.equals(expected,nativeStep(0,0,0,0,0)),core+" duplicate-frame handling");
                nativeClose();
            }
        }
        System.out.println("Native pixel regression PASS: six software core IDs, all three formats, padded pitch, duplicate frames");
    }
    private void test(){
        nativeInit();
        open();
        check(step()==1&&step()==2,"Initial frames");
        byte[] saved=nativeSaveState();
        check(saved!=null&&saved.length>0,"State save");
        check(step()==3,"Advance after save");
        long before=nativeStats()[0];
        check(nativeLoadState(saved),"In-game state load");
        check(nativeStats()[0]==before,"In-game load must not advance an extra frame");
        check(step()==3,"In-game restore exact frame");
        nativeClose();

        open();
        check(nativeStats()[0]==0,"Cold start");
        check(nativeRestoreMemory(0,new byte[]{7}),"Battery restore before any warmup");
        check(!nativeLoadState(new byte[0]),"Empty state rejected");
        check(nativeStats()[0]==0,"Invalid length must not advance core");
        check(nativeLoadState(saved),"Cold resume must initialise then restore");
        check(nativeStats()[0]==1,"Exactly one hidden warmup frame");
        check(nativeAudio().length==0,"Warmup audio must not escape");
        check(step()==3,"Cold resume restores exact saved position");
        // Libretro joypad A is bit 8. Simulate a buggy software core sending the HW sentinel.
        check(nativeStep(1<<8,0,0,0,0)==null,"Hardware marker must not be dereferenced by software host");
        nativeClose();
        check(!nativeLoadState(saved),"Closed core rejects state");
        testPixelFormats();
        nativeShutdown();
        System.out.println("Native regression PASS: border OFF, manual load, cold resume, invalid state, warmup audio discarded");
    }
    public static void main(String[] args){
        System.load(args[0]);
        new PocketEngine().test();
    }
}
