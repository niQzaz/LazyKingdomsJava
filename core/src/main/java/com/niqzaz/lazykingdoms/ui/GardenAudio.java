package com.niqzaz.lazykingdoms.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;
import java.util.EnumMap;

/** Device-local mix. Gameplay remains independent of the audio backend. */
public final class GardenAudio implements Disposable {
    public enum Cue {
        CLICK(.62f,65), HIT(.33f,110), BOSS(.46f,700), WIN(.48f,700);
        final float gain;
        final long gap;
        Cue(float gain,long ms){this.gain=gain;gap=ms*1000000L;}
    }
    private final Preferences prefs=Gdx.app.getPreferences("lk-mix");
    private final EnumMap<Cue,Sound> sounds=new EnumMap<>(Cue.class);
    private final long[] next=new long[Cue.values().length];
    private Music track;
    private boolean suspended;
    public boolean music(){return prefs.getBoolean("music",true);}
    public boolean effects(){return prefs.getBoolean("effects",true);}
    public GardenAudio(){
        if(Gdx.audio==null)return;
        for(Cue cue:Cue.values())try{
            sounds.put(cue,Gdx.audio.newSound(Gdx.files.internal("story/"+cue.name().toLowerCase(java.util.Locale.ROOT)+".ogg")));
        }catch(RuntimeException ex){Gdx.app.error("Audio",cue.name(),ex);}
        try{
            track=Gdx.audio.newMusic(Gdx.files.internal("story/music.ogg"));
            track.setLooping(true);
            track.setVolume(.235f);
            resume();
        }catch(RuntimeException ex){Gdx.app.error("Audio","Music unavailable",ex);}
    }
    public void toggleMusic(){
        prefs.putBoolean("music",!music()).flush();
        if(track!=null){if(music()&&!suspended)track.play();else track.pause();}
    }
    public void toggleEffects(){
        prefs.putBoolean("effects",!effects()).flush();
        if(!effects())silence();else play(Cue.CLICK);
    }
    public void play(Cue cue){
        Sound sound=sounds.get(cue);
        long now=System.nanoTime();
        if(suspended||!effects()||sound==null||now<next[cue.ordinal()])return;
        next[cue.ordinal()]=now+cue.gap;
        sound.stop();
        sound.play(cue.gain);
    }
    private void silence(){for(Sound s:sounds.values())s.stop();}
    public void pause(){suspended=true;silence();if(track!=null)track.pause();}
    public void resume(){suspended=false;if(track!=null&&music()&&!track.isPlaying())track.play();}
    @Override public void dispose(){for(Sound s:sounds.values())s.dispose();if(track!=null)track.dispose();}
}
