package com.pup.bataan.cosmos.repository;

import com.pup.bataan.cosmos.entity.Room;
import com.pup.bataan.cosmos.entity.RoomStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    long countByStatus(RoomStatus status);
    long countByArchivedFalse();
    long countByStatusAndArchivedFalse(RoomStatus status);
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    List<Room> findAllByOrderByNameAsc();

    List<Room> findAllByOrderByIdAsc();

        List<Room> findByNameContainingIgnoreCaseOrBuildingContainingIgnoreCaseOrCodeContainingIgnoreCase(
                String name,
                String building,
                String code
            );
}
