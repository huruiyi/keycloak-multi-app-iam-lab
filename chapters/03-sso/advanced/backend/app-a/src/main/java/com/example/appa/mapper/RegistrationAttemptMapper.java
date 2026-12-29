package com.example.appa.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface RegistrationAttemptMapper {
    long countExisting(@Param("username") String username, @Param("email") String email);
    int insertAttempt(@Param("id") String id, @Param("ownershipToken") String ownershipToken,
                      @Param("owner") String owner, @Param("target") String target,
                      @Param("username") String username, @Param("email") String email);
    Map<String,Object> findAttempt(@Param("id") String id);
    Map<String,Object> lockAttempt(@Param("id") String id);
    long countLinked(@Param("remoteId") String remoteId);
    long countMatching(@Param("remoteId") String remoteId, @Param("username") String username,
                      @Param("email") String email);
    boolean isDue(@Param("id") String id);
    int insertLocal(@Param("username") String username, @Param("email") String email,
                    @Param("passwordHash") String passwordHash, @Param("remoteId") String remoteId);
    int move(@Param("id") String id, @Param("state") String state, @Param("remoteId") String remoteId,
             @Param("retries") int retries, @Param("error") String error, @Param("delay") long delay);
    int recordReviewEvent(@Param("id") String id, @Param("finding") String finding);
    int observeReview(@Param("id") String id, @Param("finding") String finding, @Param("remoteId") String remoteId);
    List<String> reviewDueIds(@Param("owner") String owner);
    List<Map<String,Object>> stateCounts(@Param("owner") String owner);
    List<String> dueIds(@Param("owner") String owner);
}
