package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.content.DefenderType;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;
import static com.niqzaz.lazykingdoms.profile.Profile.Status.*;
import static com.niqzaz.lazykingdoms.profile.SaveRepository.LoadStatus.*;
import static com.niqzaz.lazykingdoms.content.DefenderType.*;

public class ProfilePersistenceTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    Path dir;SaveRepository repo;ProfileService service;
    @Before public void setUp()throws Exception{
        dir=folder.newFolder().toPath();repo=new SaveRepository(dir);service=new ProfileService(repo);
    }
    private Profile load(){var r=service.open(false,false);assertTrue(r.notice(),r.ready());return r.profile();}
    private Path primary(){return dir.resolve("profile.json");}
    private Path backup(){return dir.resolve("profile.bak");}
    private ProfileService reopen(){var s=new ProfileService(new SaveRepository(dir));assertTrue(s.open(false,false).ready());return s;}
    @Test public void freshAndPreferencesPersist(){
        var p=service.open(true,false).profile();assertNotNull(p);assertEquals(150,p.wallet().gold());assertEquals(0,p.wallet().biomass());assertEquals(0,p.wallet().wisdomSeeds());
        assertEquals(Set.of(FIRE_SLIME,NATURE_FLOWER),p.progress().unlocked());assertTrue(p.largeText());
        assertEquals(p,reopen().snapshot());service.setLargeText(false);assertFalse(reopen().snapshot().largeText());
        assertEquals(p.profileId(),reopen().snapshot().profileId());
    }
    @Test public void reducedMotionPersistsIndependentlyOfLargeText(){
        var p=load();assertFalse(p.reducedMotion());
        service.setReducedMotion(true);
        var reduced=reopen().snapshot();assertTrue(reduced.reducedMotion());assertFalse(reduced.largeText());
        assertEquals(p.revision()+1,reduced.revision());
        service.setLargeText(true);
        var both=reopen().snapshot();assertTrue(both.reducedMotion());assertTrue(both.largeText());
        service.setReducedMotion(false);
        var onlyLarge=reopen().snapshot();assertFalse(onlyLarge.reducedMotion());assertTrue(onlyLarge.largeText());
        var revision=service.snapshot().revision();service.setReducedMotion(false);assertEquals(revision,service.snapshot().revision());
    }
    @Test public void reducedMotionCodecIsBackwardCompatibleWithV1Saves(){
        var p=load();var codec=new ProfileCodec();
        String legacyJson=new String(codec.encode(p),java.nio.charset.StandardCharsets.UTF_8);
        assertFalse(legacyJson.contains("reducedMotion"));
        assertFalse(codec.decode(legacyJson.getBytes(java.nio.charset.StandardCharsets.UTF_8)).profile().reducedMotion());
        var enabled=p.settings(p.largeText(),true);
        String enabledJson=new String(codec.encode(enabled),java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(enabledJson.contains("\"reducedMotion\":true"));
        assertEquals(enabled,codec.decode(enabledJson.getBytes(java.nio.charset.StandardCharsets.UTF_8)).profile());
        var tampered=enabledJson.replace("\"reducedMotion\":true","\"reducedMotion\":false");
        assertThrows(IllegalArgumentException.class,()->codec.decode(tampered.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    @Test public void codecRoundtripLongSeedAndImmutableSets(){
        var p=load();var codec=new ProfileCodec();
        var run=new Profile.Run(1,Profile.Mode.CAMPAIGN,"quiet_path",Long.MIN_VALUE,0,false);
        var next=p.start(run);assertEquals(next,codec.decode(codec.encode(next)).profile());
        assertThrows(UnsupportedOperationException.class,()->next.progress().unlocked().clear());
    }
    @Test public void firstAndRepeatRewardUnlockAtomicAndIdempotent(){
        load();var run=service.beginCampaign("quiet_path");var r=service.settle(run,VICTORY,0);
        assertEquals(80,r.credited().gold());assertTrue(r.firstClear());assertEquals(Set.of(WATER_SLIME,ELECTRIC_FLOWER),r.newlyUnlocked());assertEquals(230,service.snapshot().wallet().gold());
        var revision=service.snapshot().revision();assertEquals(r,service.settle(run,VICTORY,0));assertEquals(revision,service.snapshot().revision());
        var s=reopen();assertEquals(r,s.settle(run,VICTORY,0));assertEquals(230,s.snapshot().wallet().gold());
        assertEquals(4,s.snapshot().progress().unlocked().size());assertEquals(Integer.valueOf(1),s.snapshot().progress().slimeLevels().get(WATER_SLIME));
        var next=s.beginCampaign("quiet_path");assertEquals(run.runSeq()+1,next.runSeq());
        var repeat=s.settle(next,VICTORY,7);assertFalse(repeat.firstClear());assertEquals(27,repeat.credited().gold());assertEquals(257,reopen().snapshot().wallet().gold());
        assertThrows(ProfileService.SaveFailure.class,()->s.settle(run,VICTORY,0));
    }
    @Test public void abandonedAndDefeatedNeverPay(){
        load();var run=service.beginCampaign("quiet_path");var r=service.settle(run,DEFEAT,0);
        assertEquals(Wallet.ZERO,r.credited());assertFalse(r.firstClear());assertEquals(150,service.snapshot().wallet().gold());
        var next=service.beginCampaign("quiet_path");assertEquals(ABANDONED,service.abandon(next).status());assertEquals(150,reopen().snapshot().wallet().gold());
        assertTrue(reopen().snapshot().progress().clearedLevelIds().isEmpty());
    }
    @Test public void coldRestartAbandonsUnfinishedRunEvenBeforeWave(){
        load();var run=service.beginCampaign("quiet_path");assertEquals(run,new SaveRepository(dir).open(false).profile().activeRun());
        var s=reopen();assertNull(s.snapshot().activeRun());assertEquals(ABANDONED,s.snapshot().lastSettlement().status());assertEquals(150,s.snapshot().wallet().gold());
        assertEquals(ABANDONED,s.settle(run,VICTORY,50).status());assertEquals(150,s.snapshot().wallet().gold());
        assertEquals(run.runSeq()+1,s.beginCampaign("quiet_path").runSeq());
    }
    @Test public void cannotBeginTwiceOrSettleWrongToken(){
        load();var run=service.beginCampaign("quiet_path");
        assertThrows(ProfileService.SaveFailure.class,()->service.beginCampaign("quiet_path"));
        var wrong=new Profile.Run(run.runSeq(),run.mode(),run.levelId(),run.seed()+1,run.epoch(),false);
        assertThrows(ProfileService.SaveFailure.class,()->service.settle(wrong,VICTORY,0));
        assertThrows(IllegalArgumentException.class,()->service.settle(run,VICTORY,51));
        assertEquals(run,service.snapshot().activeRun());assertEquals(150,service.snapshot().wallet().gold());
    }
    @Test public void walletLimitsNoPartialDebit(){
        assertThrows(IllegalArgumentException.class,()->new Wallet(-1,0,0));
        assertThrows(IllegalArgumentException.class,()->new Wallet(Wallet.GOLD_CAP+1,0,0));
        var w=new Wallet(999_999,9999,999);var g=w.grant(new Wallet(80,5,3));
        assertEquals(new Wallet(1,1,1),g.credited());assertEquals(new Wallet(79,4,2),g.overflow());
        assertEquals(new Wallet(1_000_000,10_000,1_000),g.balance());
        assertTrue(w.debit(new Wallet(1_000_000,1,1)).isEmpty());assertEquals(new Wallet(999_998,9998,998),w.debit(new Wallet(1,1,1)).orElseThrow());
    }
    @Test public void goldOverflowRecordedNotHidden()throws Exception{
        var p=load();var capped=new Profile(p.profileId(),p.revision()+1,p.epoch(),p.nextRunSeq(),null,null,new Wallet(999_990,0,0),p.progress(),p.largeText(),p.meta());
        assertEquals(SaveRepository.CommitStatus.SUCCESS,repo.commit(p,capped));var s=reopen();var run=s.beginCampaign("quiet_path");
        var r=s.settle(run,VICTORY,50);assertEquals(10,r.credited().gold());assertEquals(120,r.overflow().gold());assertEquals(1_000_000,reopen().snapshot().wallet().gold());
    }
    @Test public void truncatedPrimaryRestoresBackupPreservesOriginalAndAbandons()throws Exception{
        load();var run=service.beginCampaign("quiet_path");service.settle(run,VICTORY,0);
        Files.writeString(primary(),"{broken");
        var s=new ProfileService(new SaveRepository(dir));var restored=s.open(false,false);
        assertEquals(RECOVERED,restored.status());assertTrue(restored.notice().contains("резервная"));
        assertEquals(150,s.snapshot().wallet().gold());assertEquals(ABANDONED,s.snapshot().lastSettlement().status());
        assertEquals(ABANDONED,s.settle(run,VICTORY,0).status());
        try(var paths=Files.list(dir.resolve("recovery"))){assertTrue(paths.anyMatch(p->{try{return Files.readString(p).equals("{broken");}catch(Exception e){return false;}}));}
    }
    @Test public void invalidChecksumRestoresBackup()throws Exception{
        load();service.setLargeText(true);String content=Files.readString(primary()).replace("\"gold\":150","\"gold\":151");
        assertNotEquals(Files.readString(primary()),content);Files.writeString(primary(),content);
        var r=repo.open(false);assertEquals(RECOVERED,r.status());assertEquals(150,r.profile().wallet().gold());
    }
    @Test public void bothCorruptBlockUntilExplicitReset()throws Exception{
        load();service.setLargeText(true);byte[] x={1,2,3};byte[] y={4,5};Files.write(primary(),x);Files.write(backup(),y);
        var r=repo.open(false);assertEquals(CORRUPT,r.status());assertNull(r.profile());
        assertArrayEquals(x,Files.readAllBytes(primary()));assertArrayEquals(y,Files.readAllBytes(backup()));
        var reset=repo.resetCorrupt(false);assertTrue(reset.ready());assertEquals(150,reset.profile().wallet().gold());assertNotEquals(load().profileId(),"");
        try(var paths=Files.list(dir.resolve("recovery"))){assertTrue(paths.count()>=2);}
    }
    @Test public void futureSchemaProtectedEvenWithBackupAndResetRequest()throws Exception{
        load();service.setLargeText(true);String raw="{\"schemaVersion\":99,\"data\":\"future\"}";Files.writeString(primary(),raw);
        assertEquals(UNSUPPORTED,repo.open(false).status());assertEquals(UNSUPPORTED,repo.resetCorrupt(false).status());assertEquals(raw,Files.readString(primary()));
    }
    @Test public void v0FixtureMigratesAndPreservesWalletAndProgress()throws Exception{
        try(var in=getClass().getResourceAsStream("/saves/profile-v0.json")){assertNotNull(in);Files.write(primary(),in.readAllBytes());}
        var r=repo.open(false);assertTrue(r.notice().contains("обновлён"));assertEquals(8,r.profile().revision());
        assertEquals(new Wallet(321,12,2),r.profile().wallet());assertTrue(r.profile().largeText());assertFalse(r.profile().reducedMotion());assertTrue(r.profile().progress().clearedLevelIds().contains("quiet_path"));
        assertTrue(r.profile().progress().unlocked().contains(WATER_SLIME));assertFalse(new ProfileCodec().decode(Files.readAllBytes(primary())).migrated());
        assertTrue(new ProfileCodec().decode(Files.readAllBytes(backup())).migrated());
        assertEquals(r.profile(),repo.open(false).profile());
    }
    @Test public void missingPrimaryWithValidBackupRecovers()throws Exception{
        load();service.setLargeText(true);Files.delete(primary());
        assertEquals(RECOVERED,repo.open(false).status());assertTrue(Files.exists(primary()));
    }
    @Test public void staleTempNeverBecomesUncommittedReward()throws Exception{
        var p=load();Files.write(dir.resolve("profile.tmp"),new ProfileCodec().encode(p.settings(true)));
        assertEquals(p,repo.open(false).profile());
    }
    @Test public void conflictRejectsStaleWriter(){
        var p=load();var stale=p.settings(true);service.setLargeText(true);service.setLargeText(false);
        assertEquals(SaveRepository.CommitStatus.CONFLICT,repo.commit(p,stale));assertFalse(reopen().snapshot().largeText());
    }
    @Test public void faultBeforePrimaryReplaceRetryExactlyOnce()throws Exception{
        for(var point:List.of(SaveRepository.Checkpoint.TEMP_FLUSHED,SaveRepository.Checkpoint.BACKUP_REPLACED)){
            Path path=folder.newFolder().toPath();var fail=new AtomicReference<SaveRepository.Checkpoint>();
            var sr=new SaveRepository(path,p->{if(p==fail.get())throw new IOException("Injected "+p);});var s=new ProfileService(sr);
            assertTrue(s.open(false,false).ready());var run=s.beginCampaign("quiet_path");fail.set(point);
            assertThrows(ProfileService.SaveFailure.class,()->s.settle(run,VICTORY,0));assertEquals(150,s.snapshot().wallet().gold());
            assertEquals(150,new SaveRepository(path).open(false).profile().wallet().gold());
            fail.set(null);assertEquals(80,s.settle(run,VICTORY,0).credited().gold());assertEquals(230,s.snapshot().wallet().gold());
            assertEquals(80,s.settle(run,VICTORY,0).credited().gold());assertEquals(230,new SaveRepository(path).open(false).profile().wallet().gold());
        }
    }
    @Test public void faultAfterRenameIsVerifiedSuccessNotRepeated()throws Exception{
        var fail=new AtomicReference<SaveRepository.Checkpoint>();
        var sr=new SaveRepository(dir,p->{if(p==fail.get())throw new IOException("Injected after rename");});var s=new ProfileService(sr);
        assertTrue(s.open(false,false).ready());var run=s.beginCampaign("quiet_path");fail.set(SaveRepository.Checkpoint.PRIMARY_REPLACED);
        assertEquals(80,s.settle(run,VICTORY,0).credited().gold());assertEquals(230,reopen().snapshot().wallet().gold());
        assertEquals(80,s.settle(run,VICTORY,0).credited().gold());assertEquals(230,s.snapshot().wallet().gold());
    }
    @Test public void failedSettlementThenRestartCannotFarmTemp()throws Exception{
        var fail=new AtomicReference<SaveRepository.Checkpoint>();
        var sr=new SaveRepository(dir,p->{if(p==fail.get())throw new IOException("Injected");});var s=new ProfileService(sr);
        assertTrue(s.open(false,false).ready());var run=s.beginCampaign("quiet_path");fail.set(SaveRepository.Checkpoint.BACKUP_REPLACED);
        assertThrows(ProfileService.SaveFailure.class,()->s.settle(run,VICTORY,0));
        var restarted=reopen();assertEquals(ABANDONED,restarted.snapshot().lastSettlement().status());assertEquals(150,restarted.snapshot().wallet().gold());
    }
}
