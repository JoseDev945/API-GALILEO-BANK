package com.galileobank.identity.infrastructure.sqlserver;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProvinceJpaRepository extends JpaRepository<ProvinceRef, Short> {
}
