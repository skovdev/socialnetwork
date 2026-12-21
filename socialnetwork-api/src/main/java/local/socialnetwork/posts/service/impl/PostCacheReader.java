package local.socialnetwork.posts.service.impl;

import local.socialnetwork.posts.dto.CachedPost;

import local.socialnetwork.posts.repository.PostRepository;

import local.socialnetwork.shared.exception.PostNotFoundException;

import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import org.springframework.cache.annotation.Cacheable;

import org.springframework.stereotype.Component;

import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;

import static local.socialnetwork.posts.config.PostsCacheConfig.POSTS_CACHE_NAME;

/**
 * Separate bean so the {@link Cacheable} proxy is actually applied (a self-invocation inside
 * {@code PostServiceImpl} would bypass it).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PostCacheReader {

    private final PostRepository postRepository;
    private final CacheManager cacheManager;

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = POSTS_CACHE_NAME, key = "#postId")
    public CachedPost read(UUID postId) {
        return postRepository.findById(postId)
                .map(CachedPost::from)
                .orElseThrow(() -> new PostNotFoundException("Post not found for id: " + postId));
    }

    /**
     * Reads many posts at once: cache hits first, then one batched query for the rest, which is then cached.
     * Ids that no longer exist are simply absent from the result. Cache failures fall through to the database.
     */
    @Transactional(readOnly = true)
    public Map<UUID, CachedPost> readAll(Collection<UUID> postIds) {
        var cache = cacheManager.getCache(POSTS_CACHE_NAME);
        var found = new LinkedHashMap<UUID, CachedPost>();
        var misses = new ArrayList<UUID>();
        for (var postId : postIds) {
            var cached = cacheGet(cache, postId);
            if (cached != null) {
                found.put(postId, cached);
            } else {
                misses.add(postId);
            }
        }
        if (!misses.isEmpty()) {
            for (var post : postRepository.findAllById(misses)) {
                var cachedPost = CachedPost.from(post);
                found.put(cachedPost.id(), cachedPost);
                cachePut(cache, cachedPost);
            }
        }
        return found;
    }

    private CachedPost cacheGet(Cache cache, UUID postId) {
        if (cache == null) {
            return null;
        }
        try {
            return cache.get(postId, CachedPost.class);
        } catch (RuntimeException e) {
            log.warn("Cache '{}' get failed for key {}, falling back to source: {}", POSTS_CACHE_NAME, postId, e.getMessage());
            return null;
        }
    }

    private void cachePut(Cache cache, CachedPost post) {
        if (cache == null) {
            return;
        }
        try {
            cache.put(post.id(), post);
        } catch (RuntimeException e) {
            log.warn("Cache '{}' put failed for key {}: {}", POSTS_CACHE_NAME, post.id(), e.getMessage());
        }
    }
}
