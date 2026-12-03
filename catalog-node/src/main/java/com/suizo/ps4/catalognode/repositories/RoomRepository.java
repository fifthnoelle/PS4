package com.suizo.ps4.catalognode.repositories;

import com.suizo.ps4.catalognode.domain.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {
    Optional<Room> findByRoomIdAndArchivedFalse(String roomId);
    List<Room> findAllByArchivedFalse();

    Optional<Room> findByRoomId(String roomId);
    boolean existsByRoomId(String roomId);

}
