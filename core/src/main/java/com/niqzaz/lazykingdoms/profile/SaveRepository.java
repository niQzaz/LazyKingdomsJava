package com.niqzaz.lazykingdoms.profile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.Objects;
import java.util.UUID;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.StandardOpenOption.*;

/** Same-directory replace, previous verified backup, explicit recovery. Single app writer. */
public final class SaveRepository {
    public enum LoadStatus { READY, RECOVERED, CORRUPT, UNSUPPORTED, IO }
    public enum CommitStatus { SUCCESS, CONFLICT, IO }
    public enum Checkpoint { TEMP_FLUSHED, BACKUP_REPLACED, PRIMARY_REPLACED }
    @FunctionalInterface public interface Fault {void at(Checkpoint point)throws IOException;}
    public record Loaded(LoadStatus status,Profile profile,String notice) {
        public boolean ready(){return profile!=null;}
    }
    private final Path directory,primary,backup,tmp,backupTmp;
    private final ProfileCodec codec=new ProfileCodec();
    private final Fault fault;
    public SaveRepository(Path directory){this(directory,p->{});}
    public SaveRepository(Path directory,Fault fault){
        this.directory=Objects.requireNonNull(directory);this.fault=Objects.requireNonNull(fault);
        primary=directory.resolve("profile.json");backup=directory.resolve("profile.bak");
        tmp=directory.resolve("profile.tmp");backupTmp=directory.resolve("profile.bak.tmp");
    }
    private record Read(byte[] bytes,ProfileCodec.Decoded decoded){}
    private Read read(Path file)throws IOException{
        long size=Files.size(file);
        if(size<=0||size>ProfileCodec.MAX_BYTES)throw new IllegalArgumentException("Save size invalid");
        byte[] bytes=Files.readAllBytes(file);return new Read(bytes,codec.decode(bytes));
    }
    private static boolean absent(Path p){return Files.notExists(p);}
    public synchronized Loaded open(boolean legacyLargeText){
        try{
            Files.createDirectories(directory);
            Read chosen=null;boolean recovered=false;
            if(!absent(primary)){
                try{chosen=read(primary);}
                catch(ProfileCodec.UnsupportedSchema e){return blocked(LoadStatus.UNSUPPORTED,"Версия сохранения не поддерживается. Обновите игру.");}
                catch(RuntimeException e){preserve(primary);}
            }
            if(chosen==null&&!absent(backup)){
                try{chosen=read(backup);recovered=true;}
                catch(ProfileCodec.UnsupportedSchema e){return blocked(LoadStatus.UNSUPPORTED,"Версия резервной копии не поддерживается.");}
                catch(RuntimeException e){preserve(backup);}
            }
            if(chosen==null){
                if(!absent(primary)||!absent(backup)||!absent(tmp)||!absent(backupTmp)){
                    preserveIfPresent(tmp);preserveIfPresent(backupTmp);
                    return blocked(LoadStatus.CORRUPT,"Сохранение повреждено. Валидной копии нет.");
                }
                var fresh=Profile.fresh(legacyLargeText);
                replaceInitial(fresh);return new Loaded(LoadStatus.READY,fresh,"");
            }
            if(recovered){
                write(tmp,chosen.bytes);move(tmp,primary);verify(primary,chosen.decoded.profile());
            }
            var p=chosen.decoded.profile();boolean migrated=chosen.decoded.migrated();
            if(migrated){
                var upgraded=p.migrated();
                if(commit(p,upgraded)!=CommitStatus.SUCCESS)return blocked(LoadStatus.IO,"Не удалось обновить формат сохранения.");
                p=upgraded;
            }
            String notice=recovered?"Восстановлена резервная копия. Последняя операция могла быть потеряна.":migrated?"Формат сохранения обновлён.":"";
            return new Loaded(recovered?LoadStatus.RECOVERED:LoadStatus.READY,p,notice);
        }catch(IOException|RuntimeException e){return blocked(LoadStatus.IO,"Не удалось прочитать или записать сохранение. Повторите попытку.");}
    }
    private static Loaded blocked(LoadStatus s,String notice){return new Loaded(s,null,notice);}
    public synchronized CommitStatus commit(Profile expected,Profile next){
        if(!expected.profileId().equals(next.profileId())||next.revision()!=expected.revision()+1)
            throw new IllegalArgumentException("Invalid revision transition");
        try{
            Read old=read(primary);
            if(old.decoded.profile().equals(next)&&!old.decoded.migrated())return CommitStatus.SUCCESS;
            if(!old.decoded.profile().equals(expected))return CommitStatus.CONFLICT;
            write(tmp,codec.encode(next));verify(tmp,next);fault.at(Checkpoint.TEMP_FLUSHED);
            write(backupTmp,old.bytes);move(backupTmp,backup);verify(backup,expected);fault.at(Checkpoint.BACKUP_REPLACED);
            move(tmp,primary);fault.at(Checkpoint.PRIMARY_REPLACED);verify(primary,next);
            return CommitStatus.SUCCESS;
        }catch(IOException|RuntimeException e){
            // An exception after the rename is ambiguous. A verified identical revision is success, never replay credit.
            try{var r=read(primary);if(!r.decoded.migrated()&&r.decoded.profile().equals(next))return CommitStatus.SUCCESS;}
            catch(IOException|RuntimeException ignored){}
            return CommitStatus.IO;
        }
    }
    /** Only after explicit confirmation on a corrupt (not newer/IO-blocked) profile. */
    public synchronized Loaded resetCorrupt(boolean legacyLargeText){
        var state=open(legacyLargeText);
        if(state.status()!=LoadStatus.CORRUPT)return state;
        try{
            preserveIfPresent(primary);preserveIfPresent(backup);preserveIfPresent(tmp);preserveIfPresent(backupTmp);
            var fresh=Profile.fresh(legacyLargeText);
            replaceInitial(fresh);
            write(backupTmp,codec.encode(fresh));move(backupTmp,backup);verify(backup,fresh);
            return new Loaded(LoadStatus.READY,fresh,"Создан новый профиль. Повреждённые файлы сохранены.");
        }catch(IOException|RuntimeException e){return blocked(LoadStatus.IO,"Не удалось создать новый профиль.");}
    }
    private void replaceInitial(Profile profile)throws IOException{
        write(tmp,codec.encode(profile));verify(tmp,profile);move(tmp,primary);verify(primary,profile);
    }
    private void verify(Path path,Profile expected)throws IOException{
        Read r=read(path);if(!r.decoded.profile().equals(expected))throw new IOException("Verification failed");
    }
    private void preserveIfPresent(Path path)throws IOException{if(!absent(path))preserve(path);}
    private void preserve(Path path)throws IOException{
        Path recovery=directory.resolve("recovery");Files.createDirectories(recovery);
        Files.copy(path,recovery.resolve(path.getFileName()+"-"+UUID.randomUUID()+".original"));
    }
    private static void write(Path file,byte[] bytes)throws IOException{
        try(var ch=FileChannel.open(file,CREATE,TRUNCATE_EXISTING,WRITE)){
            ByteBuffer b=ByteBuffer.wrap(bytes);while(b.hasRemaining())ch.write(b);ch.force(true);
        }
    }
    private static void move(Path from,Path to)throws IOException{
        try{Files.move(from,to,ATOMIC_MOVE,REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){
            // Backup is verified before replacing a committed primary. If non-atomic replacement is interrupted,
            // loader uses the surviving valid slot and warns about possible rollback.
            Files.move(from,to,REPLACE_EXISTING);
        }
    }
}
