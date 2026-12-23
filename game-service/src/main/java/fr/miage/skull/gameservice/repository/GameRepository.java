package fr.miage.skull.gameservice.repository;

import fr.miage.skull.gameservice.model.Game;
import fr.miage.skull.gameservice.model.GameStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

public interface GameRepository extends JpaRepository<Game, UUID> {

    List<Game> findByStatusOrderByCreatedAtDesc(GameStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Game g where g.id = :id")
    Optional<Game> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
           select distinct g from Game g join g.playerGames p
           where p.userId = :userId and p.hasLeft = false and g.status in :statuses
           order by g.createdAt desc
           """)
    List<Game> findForUser(@Param("userId") UUID userId, @Param("statuses") Collection<GameStatus> statuses);

    @Query("""
           select count(g) from Game g join g.playerGames p
           where p.userId = :userId and p.hasLeft = false and g.status in :statuses
           """)
    long countActiveForUser(@Param("userId") UUID userId, @Param("statuses") Collection<GameStatus> statuses);

    @Query("select g.id from Game g where g.status = :status and g.resultSent = false")
    List<UUID> findUnsentResultIds(@Param("status") GameStatus status);

    @Query("select g.id from Game g where g.status = :status and g.lastActionAt < :cutoff")
    List<UUID> findIdleIds(@Param("status") GameStatus status, @Param("cutoff") Instant cutoff);
}