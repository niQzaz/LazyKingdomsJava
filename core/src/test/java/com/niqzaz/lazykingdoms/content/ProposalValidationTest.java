package com.niqzaz.lazykingdoms.content;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.niqzaz.lazykingdoms.battle.Synergies;
import org.junit.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static org.junit.Assert.*;

/** Validates the full 36-cell research proposal and the active 24-rule LK-07A.3a runtime subset. */
public class ProposalValidationTest {
    private static JsonValue proposal() throws Exception {
        return new JsonReader().parse(Files.readString(Path.of("../research/synergies/data/synergies-v2.proposal.json")));
    }
    private static JsonValue runtime() throws Exception {
        return new JsonReader().parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
    }
    private static Map<String,JsonValue> byId(JsonValue array){
        var map=new LinkedHashMap<String,JsonValue>();
        for(var v:array){assertNull("duplicate id "+v.getString("id"),map.put(v.getString("id"),v));}
        return map;
    }
    private static String pair(JsonValue r){return r.getString("slime")+"+"+r.getString("flower");}
    private static final Set<String> LEGACY=Set.of("fire_nature","water_electric","nature_water","electric_light","light_dark","dark_fire");
    private static final Set<String> LEGACY_EFFECTS=Set.of("ignite","chain","vampirism","critical","explosion","gold_vein");
    private static final Set<String> REWORK_IDS=Set.of("water_fire","water_nature","nature_electric","nature_dark",
            "electric_nature_spore","electric_dark","light_water","dark_water","dark_light");
    private static final Set<String> REWORK_NAMES=Set.of("Кипение","Цветение","Грозовые корни","Ядовитые тернии",
            "Электрическая сеть","Теневая молния","Преломление","Поглощение","Затмение");

    @Test public void proposalHasAll36CellsNineteenEffectsAndNineReworks() throws Exception {
        var p=proposal();
        assertEquals(2,p.getInt("schemaVersion"));
        assertEquals("elemental-evolution-v1",p.getString("ruleSetId"));
        assertEquals(2,p.getInt("maxActive"));
        var effects=byId(p.get("effects"));
        assertEquals(19,effects.size());
        var rules=byId(p.get("rules"));
        assertEquals(36,rules.size());
        // 6 legacy + 12 new grafts + 12 tier-1 forms + 6 pure resonances.
        assertEquals(6,rules.values().stream().filter(r->r.getBoolean("legacy")).count());
        assertEquals(12,rules.values().stream().filter(r->!r.getBoolean("legacy")&&"graft".equals(r.getString("kind"))&&r.getInt("tier")==0).count());
        assertEquals(12,rules.values().stream().filter(r->"form".equals(r.getString("kind"))&&r.getInt("tier")==1).count());
        assertEquals(6,rules.values().stream().filter(r->"affinity".equals(r.getString("kind"))).count());
        // Directed 6x6 matrix: every slime x flower pair exactly once.
        assertEquals(36,rules.values().stream().map(ProposalValidationTest::pair).distinct().count());
        for(var slime:List.of("fire_slime","water_slime","nature_slime","electric_slime","light_slime","dark_slime"))
            assertEquals(6,rules.values().stream().filter(r->r.getString("slime").equals(slime)).count());
        // Groups and effects are consistent.
        var declared=new HashSet<String>();
        for(var group:p.get("groups"))for(var id:group)assertTrue("duplicate effect group "+id.asString(),declared.add(id.asString()));
        assertEquals(effects.keySet(),declared);
        for(var e:effects.values()){
            var group=p.get("groups").get(e.getString("group"));
            assertNotNull("missing group "+e.getString("group"),group);
            boolean found=false;for(var member:group)if(member.asString().equals(e.getString("id")))found=true;
            assertTrue("effect "+e.getString("id")+" missing from declared group",found);
        }
        assertEquals(7,effects.values().stream().filter(e->!"form".equals(e.getString("kind"))).count());
        // Legacy cells are unchanged and keep their original effect/priority/params.
        for(var r:rules.values()){
            var effect=effects.get(r.getString("effectId"));
            assertNotNull("unknown effect "+r.getString("effectId"),effect);
            assertEquals(effect.getString("group"),r.getString("group"));
            if(LEGACY.contains(r.getString("id"))){
                assertTrue(r.getBoolean("legacy"));
                assertTrue(LEGACY_EFFECTS.contains(r.getString("effectId")));
            }else{
                assertFalse(r.getBoolean("legacy"));
            }
            assertEquals("form".equals(r.getString("kind"))?20:LEGACY.contains(r.getString("id"))?10:
                    "affinity".equals(r.getString("kind"))?0:5,r.getInt("priority"));
            if("form".equals(r.getString("kind")))assertEquals(20,r.getInt("priority"));
        }
        assertTrue(rules.values().stream().filter(r->r.getBoolean("legacy")).allMatch(r->LEGACY.contains(r.getString("id"))));
        // Six resonance recipes: each slime paired with its own flower, +25% damage / +10% radius hypothesis.
        for(var r:rules.values())if("pure_resonance".equals(r.getString("effectId"))){
            assertEquals(r.getString("slime").replace("_slime","")+"_flower",r.getString("flower"));
            assertEquals(0.25,r.get("params").getDouble("damageBonus"),1e-12);
            assertEquals(0.10,r.get("params").getDouble("radiusBonus"),1e-12);
        }
    }

    @Test public void nineOwnerDirectedSemanticReworksAreDocumentedAsProposedOnly() throws Exception {
        var p=proposal();var rules=byId(p.get("rules"));var effects=byId(p.get("effects"));
        var deferred=proposalDeferred();
        var reworks=byId(deferred.get("semanticReworks"));
        assertEquals(9,reworks.size());
        assertEquals(REWORK_IDS,reworks.keySet());
        assertEquals(REWORK_NAMES,reworks.values().stream().map(r->r.getString("proposedNameRu")).collect(java.util.stream.Collectors.toSet()));
        for(var rework:reworks.values()){
            assertEquals("PROPOSED",rework.getString("status"));
            var rule=rules.get(rework.getString("ruleId"));
            assertNotNull("reworks must reference an existing proposal rule: "+rework.getString("id"),rule);
            assertEquals(rework.getString("proposalEffectId"),rule.getString("effectId"));
            assertNotEquals(rework.getString("proposalEffectId"),rework.getString("proposedEffectId"));
            assertFalse(rework.getString("direction").isBlank());
            assertEquals(rule.getInt("tier"),rework.getInt("tier"));
            // A semantic alternative is not yet an active primitive in the research proposal.
            assertNull("proposed rework id must not masquerade as active effect",effects.get(rework.getString("proposedEffectId")));
        }
        // The proposal itself still contains the original effect ids for all 36 cells; none of the
        // nine alternatives has replaced a live rule in LK-07A.3a.
        var runtimeRules=byId(runtime().get("rules"));
        for(var rework:reworks.values()){
            var rule=runtimeRules.get(rework.getString("ruleId"));
            if(rule!=null)assertEquals(rework.getString("proposalEffectId"),rule.getString("effectId"));
        }
    }

    @Test public void runtimeCatalogIsExactlyThe24TierZeroProposalCells() throws Exception {
        var p=proposal();var r=runtime();
        assertEquals(2,r.getInt("schemaVersion"));
        assertEquals("elemental-evolution-lk07a3a",r.getString("ruleSetId"));
        assertEquals(2,r.getInt("maxActive"));
        var propRules=byId(p.get("rules"));
        var runRules=byId(r.get("rules"));
        assertEquals(24,runRules.size());
        var propEffects=byId(p.get("effects"));
        var runEffects=byId(r.get("effects"));
        assertEquals(7,runEffects.size());
        for(var e:runEffects.values()){
            assertFalse(e.getString("id")+" must not be a form effect",Synergies.Effect.valueOf(e.getString("id").toUpperCase(Locale.ROOT)).form());
            var pe=propEffects.get(e.getString("id"));
            assertNotNull(pe);
            assertEquals(pe.getString("group"),e.getString("group"));
            if(e.get("params")!=null)for(var pv:e.get("params")){
                if(pv.name.equals("element"))continue; // resonance flavor metadata, not a numeric parameter
                assertTrue("effect param "+e.getString("id")+"."+pv.name,pv.isNumber());
                assertEquals(propEffects.get(e.getString("id")).get("params").get(pv.name).asDouble(),pv.asDouble(),1e-12);
            }
        }
        for(var rv:runRules.values()){
            var expected=propRules.get(rv.getString("id"));
            assertNotNull("runtime rule is not in proposal: "+rv.getString("id"),expected);
            assertEquals(expected.getInt("tier"),0);
            assertNotEquals("form",expected.getString("kind"));
            for(String field:List.of("slime","flower","effectId","group","kind"))assertEquals(field,expected.getString(field),rv.getString(field));
            assertEquals(expected.getInt("priority"),rv.getInt("priority"));
            assertEquals(expected.getInt("tier"),rv.getInt("tier"));
            assertEquals(expected.getBoolean("legacy"),rv.getBoolean("legacy"));
            if(rv.get("params")!=null)for(var pv:rv.get("params")){
                if(!pv.isNumber())continue;
                assertTrue("rule param "+rv.getString("id")+"."+pv.name,expected.get("params").has(pv.name));
                assertEquals("rule param "+rv.getString("id")+"."+pv.name,expected.get("params").get(pv.name).asDouble(),pv.asDouble(),1e-12);
            }
            var e=runEffects.get(rv.getString("effectId"));
            assertNotNull(e);
            assertEquals(e.getString("group"),rv.getString("group"));
        }
        // Every proposal tier-0 cell is present; every tier-1 form remaining absent.
        for(var pr:propRules.values()){
            boolean active=pr.getInt("tier")==0&&!"form".equals(pr.getString("kind"));
            assertEquals("active state of "+pr.getString("id"),active,runRules.containsKey(pr.getString("id")));
        }
        // Runtime parsing produces the same 24 rules and rejects deferred forms.
        var parsed=SynergyCatalog.parse(Files.readString(Path.of("../assets/content/synergies-v2.json")));
        assertEquals("elemental-evolution-lk07a3a",parsed.ruleSetId());
        assertEquals(2,parsed.maxActive());
        assertEquals(24,parsed.rules().size());
        assertEquals(runRules.keySet(),new HashSet<>(parsed.rules().stream().map(Synergies.Rule::id).toList()));
        assertTrue(parsed.rules().stream().allMatch(x->x.tier()==0&&!x.effect().form()));
        assertEquals(6,parsed.rules().stream().filter(Synergies.Rule::legacy).count());
    }

    @Test public void deferredFormsMetadataMatchesAllTwelveProposalForms() throws Exception {
        var p=proposal();var r=runtime();
        var deferred=deferred(r);
        assertEquals("PROPOSED",deferred.getString("status"));
        var forms=byId(deferred.get("forms"));
        assertEquals(12,forms.size());
        var propRules=byId(p.get("rules"));
        for(var f:forms.values()){
            var expected=propRules.get(f.getString("id"));
            assertNotNull(expected);
            assertEquals(1,expected.getInt("tier"));
            assertEquals("form",expected.getString("kind"));
            for(String field:List.of("slime","flower","effectId","group"))assertEquals(field,expected.getString(field),f.getString(field));
            assertEquals(expected.getInt("priority"),f.getInt("priority"));
            assertEquals(1,f.getInt("tier"));
            assertEquals("PROPOSED",f.getString("status"));
            assertFalse(f.getString("nameRu").isBlank());
            assertNotNull(Synergies.Effect.valueOf(f.getString("effectId").toUpperCase(Locale.ROOT)));
        }
        for(var pr:propRules.values())if(pr.getInt("tier")==1)assertTrue(forms.containsKey(pr.getString("id")));
        assertEquals(Set.of("electric_nature_spore"),byId(deferred.get("semanticReworks")).values().stream()
                .filter(x->x.getInt("tier")==1).map(x->x.getString("ruleId")).collect(java.util.stream.Collectors.toSet()));
    }

    @Test public void runtimeParserRejectsFormRuleFormEffectAndWrongTier() throws Exception {
        String json=Files.readString(Path.of("../assets/content/synergies-v2.json"));
        String marker="\"rules\": [";
        assertTrue(json.contains(marker));
        // A form rule with its real effect id: rejected as unknown/inactive effect.
        String formRule="{\"id\":\"fire_water_steam\",\"slime\":\"fire_slime\",\"flower\":\"water_flower\",\"effectId\":\"steam\",\"group\":\"form_steam\",\"priority\":20,\"kind\":\"form\",\"tier\":1,\"legacy\":false,\"params\":{}},";
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse(json.replace(marker,marker+formRule)));
        // A tier-1 rule disguised as an active effect: rejected by explicit tier check.
        String disguised="{\"id\":\"future_tier\",\"slime\":\"fire_slime\",\"flower\":\"water_flower\",\"effectId\":\"ignite\",\"group\":\"burn\",\"priority\":20,\"kind\":\"graft\",\"tier\":1,\"legacy\":false,\"params\":{\"ratio\":0.35,\"durationTicks\":90}},";
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse(json.replace(marker,marker+disguised)));
        // A graft labelled as form kind is rejected even at tier 0.
        String formKind="{\"id\":\"future_form\",\"slime\":\"fire_slime\",\"flower\":\"water_flower\",\"effectId\":\"ignite\",\"group\":\"burn\",\"priority\":20,\"kind\":\"form\",\"tier\":0,\"legacy\":false,\"params\":{\"ratio\":0.35,\"durationTicks\":90}},";
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse(json.replace(marker,marker+formKind)));
        // A form effect declared in the effects table is rejected even if no rule uses it.
        String formEffect=",{\"id\":\"steam\",\"group\":\"burn\"}";
        int effectsEnd=json.indexOf("],",json.indexOf("\"effects\""));
        String effectInject=json.substring(0,effectsEnd)+formEffect+json.substring(effectsEnd);
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse(effectInject));
        // A rule group inconsistent with the effect group is rejected.
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse(json.replaceFirst("\"group\": \"burn\"","\"group\": \"mystery\"")));
        // Missing or non-positive resonance bonus is rejected.
        assertThrows(IllegalArgumentException.class,()->SynergyCatalog.parse(json.replaceFirst("\"damageBonus\": 0.25","\"damageBonus\": 0")));
    }

    private static JsonValue deferred(JsonValue r){
        var d=r.get("deferredForms");
        assertNotNull("deferredForms metadata missing",d);
        return d;
    }
    private static JsonValue proposalDeferred() throws Exception {return deferred(runtime());}
}
