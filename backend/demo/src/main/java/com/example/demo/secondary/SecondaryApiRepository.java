package com.example.demo.secondary;

import com.example.demo.ApiData;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SecondaryApiRepository extends JpaRepository<ApiData, Long> {

}
