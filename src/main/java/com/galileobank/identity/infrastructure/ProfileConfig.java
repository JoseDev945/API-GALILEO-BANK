package com.galileobank.identity.infrastructure;

import com.galileobank.identity.api.IdentityApi;
import com.galileobank.identity.application.GetHolderNameUseCase;
import com.galileobank.identity.application.GetProfileUseCase;
import com.galileobank.identity.application.UpdateContactUseCase;
import com.galileobank.identity.application.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea los casos de uso del perfil. */
@Configuration
class ProfileConfig {

    @Bean
    GetProfileUseCase getProfileUseCase(UserRepository users) {
        return new GetProfileUseCase(users);
    }

    @Bean
    UpdateContactUseCase updateContactUseCase(UserRepository users) {
        return new UpdateContactUseCase(users);
    }

    @Bean
    IdentityApi identityApi(UserRepository users) {
        return new GetHolderNameUseCase(users);
    }
}
