package dev.ctux.ynotfound;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccessTest {
    private String provider(java.util.function.Predicate<String> loaded, String configured) {
        return new Integrations(loaded).provider(configured);
    }

    @Test void selectsEachProviderAndNeverCombinesIndependentGrants() {
        var mods = List.of("embersteamsandclaims", "ftbchunks", "openpartiesandclaims",
            "cadmus", "flan", "elements_claims", "rysclaims", "holdfast_factions");
        for (String mod : mods) {
            assertEquals(mod, provider(mod::equals, null));
            assertEquals(mod, provider(Set.of(mod, "ftbteams")::contains, null));
            for (String other : mods) if (!mod.equals(other)) {
                var both = Set.of(mod, other);
                assertEquals("personal", provider(both::contains, null));
                assertEquals(other, provider(both::contains, other));
                assertEquals("personal", provider(mod::equals, other));
            }
        }
        assertEquals("ftbteams", provider("ftbteams"::equals, null));
        assertEquals("standalone", provider(id -> false, null));
        assertEquals("personal", provider(id -> false, "unknown"));
    }

    @Test void standaloneDoesNotResolveOptionalApis() {
        if (!Boolean.getBoolean("storage.none")) return;
        for (String name : List.of("dev.ftb.mods.ftbteams.api.Team", "dev.ftb.mods.ftbchunks.api.ClaimedChunk",
                "xaero.pac.common.server.api.OpenPACServerAPI", "earth.terrarium.cadmus.api.claims.ClaimApi",
                "io.github.flemmli97.flan.claim.Claim", "com.tac5studios.elementsclaims.claim.Claim",
                "works.repka.rysclaims.server.ClaimsServer", "dev.xmat5.holdfast.server.claims.ClaimManager",
                "dev.tysontheember.embersteamsandclaims.team.Team"))
            assertThrows(ClassNotFoundException.class, () -> Class.forName(name));
        Access.class.getDeclaredMethods();
        Access.Standalone.class.getDeclaredMethods();
        PartySearch.class.getDeclaredMethods();
        ClaimScan.class.getDeclaredConstructors();
    }
}
