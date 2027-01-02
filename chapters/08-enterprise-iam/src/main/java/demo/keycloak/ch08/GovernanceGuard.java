package demo.keycloak.ch08;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("center & governance")
class GovernanceGuard {
    final int stage;
    private final GovernanceMapper db;

    GovernanceGuard(@Value("${demo.stage}") int stage, GovernanceMapper db) {
        this.stage = stage;
        this.db = db;
    }

    void capture(int id, long revision, String actor) {
        if (stage >= 16) Management.check(db.snapshot(id, revision, actor) == 1);
    }

    // Runs inside the same revision lock as direct, post, delegated and approved grants.
    void verify() {
        if (stage >= 12) db.invalidate();
        if (stage >= 14) db.obsolete();
        if (stage >= 11) {
            var conflicts = db.conflicts();
            if (!conflicts.isEmpty())
                throw new BusinessException(
                        BusinessException.Kind.CONFLICT, "职责冲突 " + conflicts.getFirst());
        }
    }
}
