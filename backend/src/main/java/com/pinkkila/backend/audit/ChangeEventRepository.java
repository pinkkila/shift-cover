package com.pinkkila.backend.audit;

import org.springframework.data.repository.ListCrudRepository;

public interface ChangeEventRepository extends ListCrudRepository<ChangeEvent, Long> {
}
