package com.example.logikal.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.logikal.Entity.Ftrip;


@Repository
public interface Ftriprepo extends JpaRepository<Ftrip, Long>{

}
