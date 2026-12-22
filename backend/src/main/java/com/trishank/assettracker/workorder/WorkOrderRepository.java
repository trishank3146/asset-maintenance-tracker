package com.trishank.assettracker.workorder;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long>, JpaSpecificationExecutor<WorkOrder> {

    long countByAssetIdAndStatusIn(Long assetId, Collection<WorkOrderStatus> statuses);

    boolean existsByAssetId(Long assetId);

    /** Other urgent corrective work orders still open on the same asset. */
    @Query("""
            SELECT COUNT(w) FROM WorkOrder w
            WHERE w.asset.id = :assetId AND w.id <> :excludeId
              AND w.type = com.trishank.assettracker.workorder.WorkOrderType.CORRECTIVE
              AND w.priority IN (com.trishank.assettracker.workorder.WorkOrderPriority.HIGH,
                                 com.trishank.assettracker.workorder.WorkOrderPriority.CRITICAL)
              AND w.status IN (com.trishank.assettracker.workorder.WorkOrderStatus.OPEN,
                               com.trishank.assettracker.workorder.WorkOrderStatus.IN_PROGRESS)
            """)
    long countOtherUrgentCorrective(@Param("assetId") Long assetId, @Param("excludeId") Long excludeId);

    /** Open work order count per asset id. */
    @Query("SELECT w.asset.id, COUNT(w) FROM WorkOrder w WHERE w.status IN :statuses GROUP BY w.asset.id")
    List<Object[]> countOpenByAsset(@Param("statuses") Collection<WorkOrderStatus> statuses);

    @Query("SELECT w.status, COUNT(w) FROM WorkOrder w GROUP BY w.status")
    List<Object[]> countByStatus();

    @Query("SELECT w.priority, COUNT(w) FROM WorkOrder w WHERE w.status IN :statuses GROUP BY w.priority")
    List<Object[]> countActiveByPriority(@Param("statuses") Collection<WorkOrderStatus> statuses);

    /** Mean time to repair: average hours from creation to completion of corrective work (PostgreSQL). */
    @Query(value = """
            SELECT CAST(AVG(EXTRACT(EPOCH FROM (completed_at - created_at)) / 3600.0) AS DOUBLE PRECISION)
            FROM work_orders
            WHERE status = 'COMPLETED' AND type = 'CORRECTIVE'
            """, nativeQuery = true)
    Double averageCorrectiveRepairHours();

    /** Assets with the most corrective work orders: candidates for replacement (PostgreSQL). */
    @Query(value = """
            SELECT a.asset_tag AS "assetTag", a.name AS "assetName", COUNT(w.id) AS "correctiveCount"
            FROM assets a
            JOIN work_orders w ON w.asset_id = a.id
            WHERE w.type = 'CORRECTIVE'
            GROUP BY a.id, a.asset_tag, a.name
            ORDER BY "correctiveCount" DESC, a.asset_tag
            LIMIT 5
            """, nativeQuery = true)
    List<ProblemAsset> topAssetsByCorrectiveWork();

    /** Interface projection for the native query above. */
    interface ProblemAsset {
        String getAssetTag();

        String getAssetName();

        Long getCorrectiveCount();
    }
}
