package org.example.roomsense.service;


import org.example.roomsense.dto.ScanRequest;
import org.example.roomsense.dto.ScanResponse;
import org.example.roomsense.entity.AppUser;
import org.example.roomsense.entity.Reservation;
import org.example.roomsense.entity.Room;
import org.example.roomsense.repository.AppUserRepository;
import org.example.roomsense.repository.ReservationRepository;
import org.example.roomsense.repository.RoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static java.time.LocalTime.now;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ScanServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @InjectMocks
    private ScanService scanService;

    @Mock
    private ReservationRepository reservationRepository;

    @Test
    @DisplayName("Returns 404 when room doesnt exists.")
    public void handleScan_whenRoomNotFound_throws404() {

        int roomId = 1;
        ScanRequest scanRequest = new ScanRequest("CARD_123");


        when(roomRepository.findById(roomId)).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> scanService.handleScan(roomId, scanRequest)
        ).isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(exception.getReason()).isEqualTo("Room not found");
        });

        verify(roomRepository).findById(roomId);
        verifyNoInteractions(appUserRepository, reservationRepository);


    }

    @Test
    @DisplayName("Returns 404 when card is not registered")
    public void handleScan_whenCardNotRegistered_throws404() {
        int roomId = 1;
        Room room = new Room("testRoom", false);

        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));

        ScanRequest scanRequest = new ScanRequest("CARD_123");

        when(appUserRepository.findByCardUid(scanRequest.cardUid())).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> scanService.handleScan(roomId, scanRequest))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(exception.getReason()).isEqualTo("User with that card not found");
                });

        verify(roomRepository).findById(roomId);
        verify(appUserRepository).findByCardUid(scanRequest.cardUid());
        verifyNoInteractions(reservationRepository);

    }

    @Test
    @DisplayName("Check normalization of card method")
    public void handleScan_normalizesCardUidBeforeLookup() {

        int roomId = 1;
        Room room = new Room("testRoom", false);

        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));

        ScanRequest scanRequest = new ScanRequest(" CARd _123");

        when(appUserRepository.findByCardUid("CARD_123")).thenReturn(Optional.empty());

        assertThatThrownBy(
                () -> scanService.handleScan(roomId, scanRequest))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                });

        verify(appUserRepository).findByCardUid("CARD_123");
        verifyNoInteractions(reservationRepository);
    }


    @Test
    @DisplayName("Check that room status changes from CONFIRMED to ACTIVE after card usage")
    public void handleScan_CheckThatRoomStatusChanges_FromConfirmedToActiveAfterCardTap() {

        int roomId = 1;
        Room room = new Room("Room1",false);

        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));

        ScanRequest scanRequest = new ScanRequest("CARD_123");
        AppUser appUser = new AppUser("Name", scanRequest.cardUid());
        appUser.setId(1);

        when(appUserRepository.findByCardUid(scanRequest.cardUid())).thenReturn(Optional.of(appUser));

        OffsetDateTime startAt = OffsetDateTime.parse("2026-11-24T18:00:00+01:00");
        OffsetDateTime endAt = OffsetDateTime.parse("2026-11-24T19:00:00+01:00");

        Reservation reservation = new Reservation(room, appUser, startAt, endAt);
        reservation.setStatusCode("CONFIRMED");

        when(reservationRepository.findCurrentAndUpcomingReservations(
                eq(roomId)
                ,any(OffsetDateTime.class)
                ,any(OffsetDateTime.class)
                )).thenReturn(List.of(reservation));

        ScanResponse scanResponse = scanService.handleScan(roomId, scanRequest);
        assertThat(reservation.getCheckedInAt()).isNotNull();
        assertThat(reservation.getStatusCode()).isEqualTo("ACTIVE");
        assertThat(scanResponse.action()).isEqualTo("CHECK_IN");
        assertThat(scanResponse.reservationStatus()).isEqualTo("ACTIVE");
        assertThat(scanResponse.userId()).isEqualTo(appUser.getId());
        assertThat(scanResponse.roomId()).isEqualTo(roomId);
        assertThat(scanResponse.userName()).isEqualTo(appUser.getName());

        verify(reservationRepository).saveAndFlush(reservation);
    }

    @Test
    @DisplayName("Check that room status changes from ACTIVE to COMPLETED after second card usage")
    public void handleScan_CheckThatRoomStatusChanges_FromActiveToCompletedSecondCardTap() {

        int roomId = 1;
        Room room = new Room("Room1", true);
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));
        ScanRequest scanRequest = new ScanRequest("CARD_123");
        AppUser appUser = new AppUser("Name", scanRequest.cardUid());
        appUser.setId(1);
        OffsetDateTime now = OffsetDateTime.now();
        when(appUserRepository.findByCardUid("CARD_123")).thenReturn(Optional.of(appUser));
        OffsetDateTime startAt = now.minusHours(1);
        OffsetDateTime endAt = now.plusHours(1);

        Reservation reservation = new Reservation(room, appUser, startAt, endAt);
        reservation.setStatusCode("ACTIVE");
        reservation.setCheckedInAt(now.minusMinutes(30));

        when(reservationRepository.findCurrentAndUpcomingReservations(
                eq(roomId),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        )).thenReturn(List.of(reservation));
        ScanResponse scanResponse = scanService.handleScan(roomId, scanRequest);

        assertThat(scanResponse.action()).isEqualTo("CHECK_OUT");
        assertThat(scanResponse.reservationStatus()).isEqualTo("COMPLETED");
        assertThat(reservation.getStatusCode()).isEqualTo("COMPLETED");

        assertThat(reservation.getCheckedOutAt()).isNotNull();

        assertThat(reservation.getEndAt()).isEqualTo(endAt);


        assertThat(scanResponse.userId()).isEqualTo(appUser.getId());
        assertThat(scanResponse.roomId()).isEqualTo(roomId);
        assertThat(scanResponse.userName()).isEqualTo(appUser.getName());
        verify(reservationRepository).saveAndFlush(reservation);

    }

    @Test
    @DisplayName("Check that endAt is not before startAt after early arrival and second card usage")
    public void handleScan_CheckThatEndAtIsNotBeforeStartAt_AfterEarlyArrivalAndSecondCardUsage() {

        int roomId = 1;
        Room room = new Room("Room1", true);
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));
        ScanRequest scanRequest = new ScanRequest("CARD_123");
        AppUser appUser = new AppUser("Name", scanRequest.cardUid());
        appUser.setId(1);

        when(appUserRepository.findByCardUid("CARD_123")).thenReturn(Optional.of(appUser));
        OffsetDateTime startAt = OffsetDateTime.now().plusMinutes(10);
        OffsetDateTime endAt = OffsetDateTime.now().plusMinutes(70);

        Reservation reservation = new Reservation(room, appUser, startAt, endAt);
        reservation.setStatusCode("ACTIVE");
        reservation.setCheckedInAt(OffsetDateTime.now());

        when(reservationRepository.findCurrentAndUpcomingReservations(
                eq(roomId),
                any(OffsetDateTime.class),
                any(OffsetDateTime.class)
        )).thenReturn(List.of(reservation));

        ScanResponse scanResponse = scanService.handleScan(roomId, scanRequest);
        
        assertThat(scanResponse.action()).isEqualTo("IGNORED");
        assertThat(scanResponse.reservationStatus()).isEqualTo("ACTIVE");
        assertThat(reservation.getStatusCode()).isEqualTo("ACTIVE");
        assertThat(reservation.getEndAt()).isAfterOrEqualTo(reservation.getStartAt());
        assertThat(reservation.getCheckedOutAt()).isNull();
        verify(reservationRepository, never()).saveAndFlush(any(Reservation.class));

    }

    @Test
    @DisplayName("Should create an active one-hour ad-hoc reservation when no current or upcoming reservations exist")
    public void handleScan_whenNoCurrentOrUpcomingReservations_createsActiveAdHocReservation() {}



}
