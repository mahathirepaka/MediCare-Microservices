package com.medicare.analytics.repo;
import com.medicare.analytics.entity.PlatformEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
public interface PlatformEventRepository extends JpaRepository<PlatformEvent, Long> {
    @Query("select e.eventType, count(e) from PlatformEvent e where e.occurredAt >= :since group by e.eventType")
    List<Object[]> summarize(@Param("since") Instant since);
    long countByOccurredAtAfter(Instant since);
}
