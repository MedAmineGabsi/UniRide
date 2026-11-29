package ca.mcgill.ecse428.UniRide_Backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ca.mcgill.ecse428.UniRide_Backend.model.Person;
import ca.mcgill.ecse428.UniRide_Backend.model.PersonRole;
import ca.mcgill.ecse428.UniRide_Backend.model.PersonRoleAssignment;

public interface PersonRoleAssignmentRepository extends JpaRepository<PersonRoleAssignment, Integer> {

    @Query("select a.role from PersonRoleAssignment a where a.person.id = :personId")
    List<PersonRole> findRolesByPersonId(@Param("personId") Integer personId);

    /** The person who holds this role (e.g. the person behind a ride's Driver). */
    @Query("select a.person from PersonRoleAssignment a where a.role.id = :roleId")
    Optional<Person> findPersonByRoleId(@Param("roleId") Integer roleId);
}
