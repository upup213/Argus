package org.example.alert;

/** Standalone entry for the reproducible isolated PostgreSQL replay. */
public class AlertManualJointProbe {
    public static void main(String[] args) throws Exception {
        String jdbc=System.getenv("ARGUS_REPLAY_JDBC");
        if (jdbc==null || !jdbc.matches("jdbc:postgresql://localhost:[0-9]+/argus_replay_[a-z0-9_]+"))
            throw new IllegalArgumentException("Only a disposable loopback replay database is accepted");
        new AlertManualReplayTest().investigatesWithCurrentManualAndResolvesOriginalEvent();
        if (args.length == 1 && "--automatic".equals(args[0]))
            new AutomaticDeploymentReplayTest().dispatchesOnlyAuthorizedDeploymentAndKeepsEvent();
        System.out.println("ALERT_MANUAL_JOINT_PASS");
    }
}
