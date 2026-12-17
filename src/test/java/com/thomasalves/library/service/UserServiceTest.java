package com.thomasalves.library.service;

import com.thomasalves.library.dto.UserDTO;
import com.thomasalves.library.entities.Loan;
import com.thomasalves.library.entities.Reservation;
import com.thomasalves.library.entities.User;
import com.thomasalves.library.entities.enums.LoanStatus;
import com.thomasalves.library.entities.enums.ReservationStatus;
import com.thomasalves.library.entities.enums.UserStatus;
import com.thomasalves.library.repository.UserRepository;
import com.thomasalves.library.service.exception.ObjectNotFoundException;
import com.thomasalves.library.service.exception.ResourceConflictException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldReturnAllUsers() {
        // Arrange
        User user1 = new User();
        user1.setId(1L);
        user1.setName("Thomas");

        User user2 = new User();
        user2.setId(2L);
        user2.setName("John");

        List<User> users = List.of(user1, user2);

        when(userRepository.findAll()).thenReturn(users);

        // Act
        List<User> result = userService.findAll();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertSame(user1, result.get(0));
        assertSame(user2, result.get(1));

        verify(userRepository).findAll();
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldReturnEmptyListWhenNoUsersExist() {
        // Arrange
        when(userRepository.findAll()).thenReturn(List.of());

        // Act
        List<User> result = userService.findAll();

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(userRepository).findAll();
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldReturnUserWhenIdExists() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setName("Thomas");

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        User result = userService.findById(userId);

        // Assert
        assertNotNull(result);
        assertSame(user, result);
        assertEquals(userId, result.getId());
        assertEquals("Thomas", result.getName());

        verify(userRepository).findById(userId);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenUserIdDoesNotExist() {
        // Arrange
        Long userId = 1L;

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // Act
        ObjectNotFoundException exception = assertThrows(
                ObjectNotFoundException.class,
                () -> userService.findById(userId)
        );

        // Assert
        assertEquals(
                "User not found! Id: " + userId,
                exception.getMessage()
        );

        verify(userRepository).findById(userId);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldReturnUserWhenUserIsActive() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        User result = userService.findActiveUserById(userId);

        // Assert
        assertNotNull(result);
        assertSame(user, result);
        assertEquals(UserStatus.ACTIVE, result.getStatus());

        verify(userRepository).findById(userId);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenUserIsDeactivated() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.DEACTIVATED);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class,
                () -> userService.findActiveUserById(userId)
        );

        // Assert
        assertEquals("User is not active.", exception.getMessage());
        assertEquals(UserStatus.DEACTIVATED, user.getStatus());

        verify(userRepository).findById(userId);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenSearchingForNonexistentActiveUser() {
        // Arrange
        Long userId = 1L;

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // Act
        ObjectNotFoundException exception = assertThrows(
                ObjectNotFoundException.class,
                () -> userService.findActiveUserById(userId)
        );

        // Assert
        assertEquals(
                "User not found! Id: " + userId,
                exception.getMessage()
        );

        verify(userRepository).findById(userId);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldInsertUserSuccessfully() {
        // Arrange
        User user = new User();
        user.setName("Thomas");
        user.setBirthDate(LocalDate.of(1996, 5, 20));
        user.setEmail("thomas@example.com");
        user.setPhone("912345678");
        user.setAddress("Portugal");

        when(userRepository.existsByEmailIgnoreCase("thomas@example.com"))
                .thenReturn(false);

        when(userRepository.save(user)).thenReturn(user);

        // Act
        User result = userService.insert(user);

        // Assert
        assertNotNull(result);
        assertSame(user, result);
        assertEquals("Thomas", result.getName());
        assertEquals(LocalDate.of(1996, 5, 20), result.getBirthDate());
        assertEquals("thomas@example.com", result.getEmail());
        assertEquals("912345678", result.getPhone());
        assertEquals("Portugal", result.getAddress());
        assertEquals(UserStatus.ACTIVE, result.getStatus());

        verify(userRepository)
                .existsByEmailIgnoreCase("thomas@example.com");

        verify(userRepository).save(user);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldNormalizeEmailBeforeInsertingUser() {
        // Arrange
        User user = new User();
        user.setEmail("  THOMAS@EXAMPLE.COM  ");

        String normalizedEmail = "thomas@example.com";

        when(userRepository.existsByEmailIgnoreCase(normalizedEmail))
                .thenReturn(false);

        when(userRepository.save(user)).thenReturn(user);

        // Act
        User result = userService.insert(user);

        // Assert
        assertNotNull(result);
        assertSame(user, result);
        assertEquals(normalizedEmail, result.getEmail());

        verify(userRepository)
                .existsByEmailIgnoreCase(normalizedEmail);

        verify(userRepository).save(user);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenInsertingUserWithDuplicateEmail() {
        // Arrange
        String originalEmail = "  THOMAS@EXAMPLE.COM  ";
        String normalizedEmail = "thomas@example.com";

        User user = new User();
        user.setEmail(originalEmail);

        when(userRepository.existsByEmailIgnoreCase(normalizedEmail))
                .thenReturn(true);

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class,
                () -> userService.insert(user)
        );

        // Assert
        assertEquals("Email already exists.", exception.getMessage());
        assertEquals(originalEmail, user.getEmail());

        verify(userRepository)
                .existsByEmailIgnoreCase(normalizedEmail);

        verify(userRepository, never()).save(any(User.class));
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldConvertUserDTOToUser() {
        // Arrange
        UserDTO userDTO = new UserDTO();
        userDTO.setId(1L);
        userDTO.setName("Thomas");
        userDTO.setBirthDate(LocalDate.of(1996, 5, 20));
        userDTO.setEmail("thomas@example.com");
        userDTO.setPhone("912345678");
        userDTO.setAddress("Portugal");

        // Act
        User result = userService.fromDTO(userDTO);

        // Assert
        assertNotNull(result);
        assertNull(result.getId());

        assertEquals(userDTO.getName(), result.getName());
        assertEquals(userDTO.getBirthDate(), result.getBirthDate());
        assertEquals(userDTO.getEmail(), result.getEmail());
        assertEquals(userDTO.getPhone(), result.getPhone());
        assertEquals(userDTO.getAddress(), result.getAddress());

        assertEquals(UserStatus.ACTIVE, result.getStatus());

        assertNotNull(result.getReservations());
        assertNotNull(result.getLoans());
        assertTrue(result.getReservations().isEmpty());
        assertTrue(result.getLoans().isEmpty());

        verifyNoInteractions(userRepository);
    }
    @Test
    void shouldPhysicallyDeleteUserWhenUserHasNoHistory() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        userService.delete(userId);

        // Assert
        assertTrue(user.getReservations().isEmpty());
        assertTrue(user.getLoans().isEmpty());

        verify(userRepository).findById(userId);
        verify(userRepository).delete(user);
        verify(userRepository, never()).save(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldDeactivateUserWhenUserHasHistoryWithoutActiveOperations() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.COMPLETED);
        reservation.setUser(user);

        Loan loan = new Loan();
        loan.setStatus(LoanStatus.RETURNED);
        loan.setUser(user);

        user.getReservations().add(reservation);
        user.getLoans().add(loan);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        userService.delete(userId);

        // Assert
        assertEquals(UserStatus.DEACTIVATED, user.getStatus());

        assertEquals(1, user.getReservations().size());
        assertEquals(1, user.getLoans().size());

        assertSame(reservation, user.getReservations().get(0));
        assertSame(loan, user.getLoans().get(0));

        assertEquals(
                ReservationStatus.COMPLETED,
                reservation.getStatus()
        );

        assertEquals(LoanStatus.RETURNED, loan.getStatus());

        verify(userRepository).findById(userId);
        verify(userRepository).save(user);
        verify(userRepository, never()).delete(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenDeletingUserWithActiveReservations() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setUser(user);

        user.getReservations().add(reservation);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class,
                () -> userService.delete(userId)
        );

        // Assert
        assertEquals(
                "Cannot delete user with active reservations.",
                exception.getMessage()
        );

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals(ReservationStatus.PENDING, reservation.getStatus());

        verify(userRepository).findById(userId);
        verify(userRepository, never()).delete(any(User.class));
        verify(userRepository, never()).save(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenDeletingUserWithActiveLoans() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);

        Loan loan = new Loan();
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setUser(user);

        user.getLoans().add(loan);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class,
                () -> userService.delete(userId)
        );

        // Assert
        assertEquals(
                "Cannot delete user with active loans.",
                exception.getMessage()
        );

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals(LoanStatus.ACTIVE, loan.getStatus());

        verify(userRepository).findById(userId);
        verify(userRepository, never()).delete(any(User.class));
        verify(userRepository, never()).save(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenDeletingAlreadyDeactivatedUser() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setStatus(UserStatus.DEACTIVATED);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class,
                () -> userService.delete(userId)
        );

        // Assert
        assertEquals(
                "User is already deactivated.",
                exception.getMessage()
        );

        assertEquals(UserStatus.DEACTIVATED, user.getStatus());

        verify(userRepository).findById(userId);
        verify(userRepository, never()).delete(any(User.class));
        verify(userRepository, never()).save(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenDeletingNonexistentUser() {
        // Arrange
        Long userId = 1L;

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // Act
        ObjectNotFoundException exception = assertThrows(
                ObjectNotFoundException.class,
                () -> userService.delete(userId)
        );

        // Assert
        assertEquals(
                "User not found! Id: " + userId,
                exception.getMessage()
        );

        verify(userRepository).findById(userId);
        verify(userRepository, never()).delete(any(User.class));
        verify(userRepository, never()).save(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldUpdateUserSuccessfullyAndNormalizeEmail() {
        // Arrange
        Long userId = 1L;

        User user = new User();
        user.setId(userId);
        user.setName("Old Name");
        user.setBirthDate(LocalDate.of(1990, 1, 1));
        user.setEmail("old@example.com");
        user.setPhone("111111111");
        user.setAddress("Old Address");
        user.setStatus(UserStatus.ACTIVE);

        UserDTO userDTO = new UserDTO();
        userDTO.setId(99L);
        userDTO.setName("New Name");
        userDTO.setBirthDate(LocalDate.of(1996, 5, 20));
        userDTO.setEmail("  NEW@EXAMPLE.COM  ");
        userDTO.setPhone("222222222");
        userDTO.setAddress("New Address");

        String normalizedEmail = "new@example.com";

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByEmailIgnoreCaseAndIdNot(
                normalizedEmail, userId))
                .thenReturn(false);

        // Act
        userService.update(userId, userDTO);

        // Assert
        assertEquals(userId, user.getId());
        assertEquals("New Name", user.getName());
        assertEquals(LocalDate.of(1996, 5, 20), user.getBirthDate());
        assertEquals(normalizedEmail, user.getEmail());
        assertEquals("222222222", user.getPhone());
        assertEquals("New Address", user.getAddress());
        assertEquals(UserStatus.ACTIVE, user.getStatus());

        verify(userRepository).findById(userId);

        verify(userRepository)
                .existsByEmailIgnoreCaseAndIdNot(normalizedEmail, userId);

        verify(userRepository).save(user);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldAllowUserToKeepOwnEmailDuringUpdate() {
        // Arrange
        Long userId = 1L;
        String email = "thomas@example.com";

        User user = new User();
        user.setId(userId);
        user.setName("Thomas");
        user.setBirthDate(LocalDate.of(1996, 5, 20));
        user.setEmail(email);
        user.setStatus(UserStatus.ACTIVE);

        UserDTO userDTO = new UserDTO();
        userDTO.setName("Thomas Alves");
        userDTO.setBirthDate(LocalDate.of(1996, 5, 20));
        userDTO.setEmail(email);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByEmailIgnoreCaseAndIdNot(email, userId))
                .thenReturn(false);

        // Act
        userService.update(userId, userDTO);

        // Assert
        assertEquals(userId, user.getId());
        assertEquals("Thomas Alves", user.getName());
        assertEquals(email, user.getEmail());
        assertEquals(UserStatus.ACTIVE, user.getStatus());

        verify(userRepository).findById(userId);

        verify(userRepository)
                .existsByEmailIgnoreCaseAndIdNot(email, userId);

        verify(userRepository).save(user);
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenUpdatingUserWithDuplicateEmail() {
        // Arrange
        Long userId = 1L;
        String duplicateEmail = "other@example.com";

        User user = new User();
        user.setId(userId);
        user.setName("Original Name");
        user.setBirthDate(LocalDate.of(1990, 1, 1));
        user.setEmail("original@example.com");
        user.setPhone("111111111");
        user.setAddress("Original Address");
        user.setStatus(UserStatus.ACTIVE);

        UserDTO userDTO = new UserDTO();
        userDTO.setName("New Name");
        userDTO.setBirthDate(LocalDate.of(1996, 5, 20));
        userDTO.setEmail("  OTHER@EXAMPLE.COM  ");
        userDTO.setPhone("222222222");
        userDTO.setAddress("New Address");

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByEmailIgnoreCaseAndIdNot(
                duplicateEmail, userId))
                .thenReturn(true);

        // Act
        ResourceConflictException exception = assertThrows(
                ResourceConflictException.class,
                () -> userService.update(userId, userDTO)
        );

        // Assert
        assertEquals("Email already exists.", exception.getMessage());

        assertEquals(userId, user.getId());
        assertEquals("Original Name", user.getName());
        assertEquals(LocalDate.of(1990, 1, 1), user.getBirthDate());
        assertEquals("original@example.com", user.getEmail());
        assertEquals("111111111", user.getPhone());
        assertEquals("Original Address", user.getAddress());
        assertEquals(UserStatus.ACTIVE, user.getStatus());

        verify(userRepository).findById(userId);

        verify(userRepository)
                .existsByEmailIgnoreCaseAndIdNot(duplicateEmail, userId);

        verify(userRepository, never()).save(any(User.class));
        verifyNoMoreInteractions(userRepository);
    }
    @Test
    void shouldThrowExceptionWhenUpdatingNonexistentUser() {
        // Arrange
        Long userId = 1L;

        UserDTO userDTO = new UserDTO();
        userDTO.setName("Thomas");
        userDTO.setEmail("thomas@example.com");

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        // Act
        ObjectNotFoundException exception = assertThrows(
                ObjectNotFoundException.class,
                () -> userService.update(userId, userDTO)
        );

        // Assert
        assertEquals(
                "User not found! Id: " + userId,
                exception.getMessage()
        );

        verify(userRepository).findById(userId);

        verify(userRepository, never())
                .existsByEmailIgnoreCaseAndIdNot(anyString(), anyLong());

        verify(userRepository, never()).save(any(User.class));

        verifyNoMoreInteractions(userRepository);
    }
}
