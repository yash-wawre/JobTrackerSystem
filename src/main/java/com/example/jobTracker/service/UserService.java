package com.example.jobTracker.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.jobTracker.model.User;
import com.example.jobTracker.repository.UserRepository;

import jakarta.transaction.Transactional;

@Service
@Transactional
public class UserService {
	
	 private final UserRepository userRepository;
	 
	  
	 
	  public UserService(UserRepository userRepository) {
	        this.userRepository = userRepository;
	    }

	  public User findByEmail(String email) {
		    return userRepository.findByEmail(email)
		            .orElseThrow(() -> new RuntimeException("User not found"));
		}

	    public void saveUser(User user) {
	        userRepository.save(user);
	    }
	    public User save(User user) {
	        return userRepository.save(user);
	    }
	    

	   }
