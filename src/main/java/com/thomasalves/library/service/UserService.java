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
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;


@Service
public class UserService  {

    @Autowired
    private UserRepository userRepository;


    public List<User> findAll(){

        return userRepository.findAll();
    }

    public User findById(Long id) {


        return userRepository.findById(id).orElseThrow(() -> new ObjectNotFoundException("User not found! Id: " + id ));

    }

    public User findActiveUserById(Long id) {
        User user = findById(id);

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResourceConflictException("User is not active.");
        }

        return user;
    }

    public User insert(User user) {
        String email = normalizeEmail(user.getEmail());
        if(userRepository.existsByEmailIgnoreCase(email) ) {
            throw new ResourceConflictException("Email already exists.");
        }
        user.setEmail(email);
        return userRepository.save(user);
    }


    public User fromDTO(UserDTO us){
        User user = new User();
        user.setName(us.getName());
        user.setBirthDate(us.getBirthDate());
        user.setEmail(us.getEmail());
        user.setAddress(us.getAddress());
        user.setPhone(us.getPhone());
        return user;
    }

    @Transactional
    public void delete(Long id) {
        User user = findById(id);
        if (user.getStatus() == UserStatus.DEACTIVATED) {
            throw new ResourceConflictException("User is already deactivated.");
        }
        if (user.getReservations().isEmpty() && user.getLoans().isEmpty()) {
            userRepository.delete(user);
            return;
        }
        List < Reservation> reservations = user.getReservations();
        for (Reservation reservation : reservations) {
            if (reservation.getStatus() == ReservationStatus.PENDING) {
                throw new ResourceConflictException("Cannot delete user with active reservations.");
            }
        }
        List <Loan> loans = user.getLoans();
        for (Loan loan : loans) {
            if (loan.getStatus() == LoanStatus.ACTIVE){
                throw new ResourceConflictException("Cannot delete user with active loans.");
            }
        }
        user.setStatus(UserStatus.DEACTIVATED);
        userRepository.save(user);

    }


    public void update(Long id , UserDTO userDto) {
        User user = findById(id);
        String email = normalizeEmail(userDto.getEmail());
        if(userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ResourceConflictException("Email already exists.");
        }
        updateData(user, userDto);
        user.setEmail(email);

        userRepository.save(user);
    }

    private void updateData(User user, UserDTO userDto) {
        user.setName(userDto.getName());
        user.setBirthDate(userDto.getBirthDate());
        user.setPhone(userDto.getPhone());
        user.setAddress(userDto.getAddress());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }


}