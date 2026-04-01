package com.example.logikal.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.logikal.Entity.WearHouse;

@Repository
public interface Warehouserepo extends JpaRepository<WearHouse, Long>{

	

}
