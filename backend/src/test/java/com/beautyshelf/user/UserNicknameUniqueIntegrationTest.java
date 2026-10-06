package com.beautyshelf.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UserNicknameUniqueIntegrationTest {
    @Autowired private UserRepository users;

    @Test
    void databaseRejectsDuplicateNicknameAndKeepsLegacyNullPersonalFields() {
        User first = users.saveAndFlush(new User("first@example.test", "encoded", "Same", LoginType.LOCAL));
        assertThat(first.getName()).isNull();
        assertThat(first.getGender()).isNull();

        assertThatThrownBy(() -> users.saveAndFlush(
            new User("second@example.test", "encoded", "Same", LoginType.LOCAL)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }
}
