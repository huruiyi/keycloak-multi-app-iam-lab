package demo.keycloak.ch08;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class GovernanceTest {
    private Decision decision(String... scopes) {
        var rules =
                java.util.Arrays.stream(scopes)
                        .map(
                                s ->
                                        new Decision.Rule(
                                                s, s.equals("CUSTOM") ? 10 : null, "VIEW", "测试"))
                        .toList();
        return new Decision(
                "me",
                "lisi",
                "李四",
                "erp",
                1,
                4,
                List.of(),
                List.of(),
                List.of(4, 13),
                List.of(),
                List.of(),
                Map.of("purchase:order:read", rules),
                1);
    }

    @Test
    void sqlScopeMatchesRowDecisionForEveryCombination() {
        var scopes = List.of("OWN", "DEPT", "TREE", "CUSTOM", "TENANT");
        for (int mask = 0; mask < 32; mask++) {
            var chosen = new java.util.ArrayList<String>();
            for (int i = 0; i < 5; i++) if ((mask & (1 << i)) != 0) chosen.add(scopes.get(i));
            var d = decision(chosen.toArray(String[]::new));
            var scope = Documents.scope(d, "purchase:order:read");
            for (var owner : List.of("me", "other")) {
                for (int org : List.of(1, 4, 7, 10, 13)) {
                    boolean visible =
                            scope.unrestricted()
                                    || (scope.own() && owner.equals(d.subject()))
                                    || scope.orgs().contains(org);
                    assertEquals(
                            d.allows("purchase:order", "read", owner, org),
                            visible,
                            chosen.toString());
                }
            }
            var denied = Documents.scope(d, "purchase:order:export");
            assertFalse(denied.unrestricted() || denied.own() || !denied.orgs().isEmpty());
        }
    }

    @Test
    void conflictRuleStartsInChapterEleven() {
        var db = mock(GovernanceMapper.class);
        when(db.conflicts()).thenReturn(List.of("部门角色与直接角色冲突"));
        new GovernanceGuard(10, db).verify();
        verify(db, never()).conflicts();
        assertEquals(
                BusinessException.Kind.CONFLICT,
                assertThrows(BusinessException.class, () -> new GovernanceGuard(11, db).verify())
                        .kind);
    }

    @Test
    void scheduledReviewOpensDueCampaignAndAdvancesItsPlanOnce() {
        var db = mock(GovernanceMapper.class);
        var admin = mock(ManagementMapper.class);
        var service =
                new GovernanceService(db, admin, null, new GovernanceGuard(14, db), null, null);
        when(db.due()).thenReturn(true, false);
        when(db.plans()).thenReturn(List.of(new GovernanceMapper.Plan(2, "oa", 30)));
        service.tick();
        service.tick();
        verify(db).campaign(2, "oa");
        verify(db).schedule(2, "oa", 30);
        verify(admin).incrementRevision();
        verify(db, never()).campaign(1, "erp");
    }
}
