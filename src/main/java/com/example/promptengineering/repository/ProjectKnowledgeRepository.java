package com.example.promptengineering.repository;

import com.example.promptengineering.entity.ProjectKnowledge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectKnowledgeRepository extends JpaRepository<ProjectKnowledge, Long> {

    interface PathValue {
        String getPath();
        String getValue();
    }

    interface PathMeta {
        String getPath();
        int getLength();
    }

    @Query(value = """
        SELECT value 
        FROM project_knowledge 
        WHERE project_id = :projectId 
          AND path = text2ltree(:path)
    """, nativeQuery = true)
    Optional<String> findValue(@Param("projectId") Long projectId, @Param("path") String path);

    @Query(value = """
        SELECT path::text AS path, length(value) AS length
        FROM project_knowledge
        WHERE project_id = :projectId
          AND (:prefix IS NULL OR path <@ text2ltree(:prefix))
        ORDER BY path ASC
        LIMIT :limit
    """, nativeQuery = true)
    List<PathMeta> findSubtreeMeta(
            @Param("projectId") Long projectId,
            @Param("prefix") String prefix,
            @Param("limit") int limit
    );

    @Query(value = "SELECT path::text AS path, value FROM project_knowledge WHERE project_id = :projectId ORDER BY path ASC", nativeQuery = true)
    List<PathValue> findAllForProject(@Param("projectId") Long projectId);

    @Query(value = """
        SELECT path::text AS path, value
        FROM project_knowledge
        WHERE project_id = :projectId
          AND path <@ text2ltree(:prefix)
        ORDER BY path ASC
        LIMIT :limit
    """, nativeQuery = true)
    List<PathValue> findSubtreeWithValues(
            @Param("projectId") Long projectId,
            @Param("prefix") String prefix,
            @Param("limit") int limit
    );

    @Query(value = """
        SELECT path::text AS path, value
        FROM project_knowledge
        WHERE project_id = :projectId
          AND value ILIKE concat('%', :query, '%')
        LIMIT :limit
    """, nativeQuery = true)
    List<PathValue> searchByValue(
            @Param("projectId") Long projectId,
            @Param("query") String query,
            @Param("limit") int limit
    );

    @Modifying
    @Transactional
    @Query(value = """
        INSERT INTO project_knowledge (project_id, path, value, created_at, updated_at)
        VALUES (:projectId, text2ltree(:path), :value, now(), now())
        ON CONFLICT (project_id, path) 
        DO UPDATE SET value = EXCLUDED.value, updated_at = now()
    """, nativeQuery = true)
    void upsert(
            @Param("projectId") Long projectId,
            @Param("path") String path,
            @Param("value") String value
    );

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM project_knowledge
        WHERE project_id = :projectId
          AND path <@ text2ltree(:path)
    """, nativeQuery = true)
    int deleteSubtree(@Param("projectId") Long projectId, @Param("path") String path);
}