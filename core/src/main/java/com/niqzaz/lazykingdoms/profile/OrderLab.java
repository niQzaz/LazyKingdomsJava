package com.niqzaz.lazykingdoms.profile;

import com.niqzaz.lazykingdoms.content.CampaignLevel;
import java.nio.file.Path;

/** Isolated, persistent debug save. Never mutate the caller's repository or copy its data. */
public final class OrderLab {
    private OrderLab(){}
    public static SaveRepository repository(Path root){
        var store=new SaveRepository(root.resolve("royal-orders-lab"));
        var loaded=store.open(false);
        if(loaded.ready()&&loaded.profile().epoch()==0){
            var p=loaded.profile();
            var progress=Profile.Progress.initial();
            for(var level:CampaignLevel.values())progress=progress.unlock(java.util.Set.copyOf(level.unlocks));
            var demo=new Profile(p.profileId(),p.revision()+1,1,1,null,null,p.wallet(),progress,
                    false,false,Profile.Meta.initial(),Incubator.empty());
            if(store.commit(p,demo)!=SaveRepository.CommitStatus.SUCCESS)
                throw new ProfileService.SaveFailure("Не удалось создать тестовый профиль.");
        }
        return store;
    }
}
