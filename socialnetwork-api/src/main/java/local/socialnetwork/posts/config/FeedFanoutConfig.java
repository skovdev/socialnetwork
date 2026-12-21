package local.socialnetwork.posts.config;

import local.socialnetwork.core.config.FeedTimelineProperties;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Executor that runs feed fan-out. A plain {@link Executor} (not a {@code TaskExecutor}) on purpose, so it is
 * never picked up as the default executor for {@code @Async}.
 */
@Configuration(proxyBeanMethods = false)
public class FeedFanoutConfig {

    /**
     * One virtual thread per fan-out, or the calling thread when {@code socialnetwork.feed.timeline.fanout-async}
     * is false (used by tests to assert on timelines without waiting).
     */
    @Bean(name = "feedFanoutExecutor", destroyMethod = "")
    Executor feedFanoutExecutor(FeedTimelineProperties properties) {
        return properties.fanoutAsync() ? Executors.newVirtualThreadPerTaskExecutor() : Runnable::run;
    }
}
