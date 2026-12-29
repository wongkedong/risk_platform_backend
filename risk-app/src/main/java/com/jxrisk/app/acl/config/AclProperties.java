package com.jxrisk.app.acl.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Configuration for the ACL anti-corruption layer: fin node pools, batch endpoint,
 * callback HMAC protection and ACL persistence.
 */
@Component
@ConfigurationProperties(prefix = "acl")
public class AclProperties {

    private Fin fin = new Fin();
    private Batch batch = new Batch();
    private Callback callback = new Callback();
    private Persistence persistence = new Persistence();

    public Fin getFin() {
        return fin;
    }

    public void setFin(Fin fin) {
        this.fin = fin == null ? new Fin() : fin;
    }

    public Batch getBatch() {
        return batch;
    }

    public void setBatch(Batch batch) {
        this.batch = batch == null ? new Batch() : batch;
    }

    public Callback getCallback() {
        return callback;
    }

    public void setCallback(Callback callback) {
        this.callback = callback == null ? new Callback() : callback;
    }

    public Persistence getPersistence() {
        return persistence;
    }

    public void setPersistence(Persistence persistence) {
        this.persistence = persistence == null ? new Persistence() : persistence;
    }

    public static class Fin {
        private NodeGroup online = NodeGroup.onlineDefaults();
        private NodeGroup heavy = NodeGroup.heavyDefaults();

        public NodeGroup getOnline() {
            return online;
        }

        public void setOnline(NodeGroup online) {
            this.online = online == null ? NodeGroup.onlineDefaults() : online;
        }

        public NodeGroup getHeavy() {
            return heavy;
        }

        public void setHeavy(NodeGroup heavy) {
            this.heavy = heavy == null ? NodeGroup.heavyDefaults() : heavy;
        }
    }

    public static class NodeGroup {
        private List<String> nodes = new ArrayList<>();
        private Duration timeout = Duration.ofSeconds(30);
        private int maxConcurrency = 32;
        private long maxRows = 50_000L;

        public static NodeGroup onlineDefaults() {
            NodeGroup group = new NodeGroup();
            group.timeout = Duration.ofSeconds(30);
            group.maxConcurrency = 32;
            group.maxRows = 50_000L;
            return group;
        }

        public static NodeGroup heavyDefaults() {
            NodeGroup group = new NodeGroup();
            group.timeout = Duration.ofMinutes(30);
            group.maxConcurrency = 16;
            group.maxRows = Long.MAX_VALUE;
            return group;
        }

        public List<String> getNodes() {
            return nodes;
        }

        public void setNodes(List<String> nodes) {
            this.nodes = nodes == null ? new ArrayList<>() : new ArrayList<>(nodes);
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout == null ? Duration.ofSeconds(30) : timeout;
        }

        public int getMaxConcurrency() {
            return maxConcurrency;
        }

        public void setMaxConcurrency(int maxConcurrency) {
            this.maxConcurrency = maxConcurrency;
        }

        public long getMaxRows() {
            return maxRows;
        }

        public void setMaxRows(long maxRows) {
            this.maxRows = maxRows;
        }
    }

    public static class Batch {
        private String baseUrl = "http://127.0.0.1:8214";
        private Duration timeout = Duration.ofSeconds(15);
        private int unknownStatusThreshold = 30;

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout == null ? Duration.ofSeconds(15) : timeout;
        }

        public int getUnknownStatusThreshold() {
            return unknownStatusThreshold;
        }

        public void setUnknownStatusThreshold(int unknownStatusThreshold) {
            this.unknownStatusThreshold = unknownStatusThreshold;
        }
    }

    public static class Callback {
        private String hmacSecret = "";
        private Duration replayWindow = Duration.ofMinutes(5);

        public String getHmacSecret() {
            return hmacSecret;
        }

        public void setHmacSecret(String hmacSecret) {
            this.hmacSecret = hmacSecret;
        }

        public Duration getReplayWindow() {
            return replayWindow;
        }

        public void setReplayWindow(Duration replayWindow) {
            this.replayWindow = replayWindow == null ? Duration.ofMinutes(5) : replayWindow;
        }
    }

    public static class Persistence {
        private String jdbcUrl = "";
        private String username = "";
        private String password = "";

        public String getJdbcUrl() {
            return jdbcUrl;
        }

        public void setJdbcUrl(String jdbcUrl) {
            this.jdbcUrl = jdbcUrl;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}
