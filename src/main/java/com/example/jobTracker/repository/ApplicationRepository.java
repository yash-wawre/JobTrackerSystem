package com.example.jobTracker.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.jobTracker.model.Application;
import com.example.jobTracker.model.User;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

	List<Application> findByUser(User user);

	long countByUser(User user);

	long countByUserAndStatus(User user, String status);
	
	long countByUserAndPlatform(User user, String platform);

	long countByUserAndPlatformAndStatus(User user, String platform, String status);
}