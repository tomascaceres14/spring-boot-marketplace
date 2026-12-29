package com.tomasdev.localmarket.config;
import lombok.RequiredArgsConstructor;
import org.modelmapper.Conditions;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.context.annotation.*;
import org.springframework.ui.Model;

@Configuration
@RequiredArgsConstructor
public class ModelMapperConfig {

    @Bean
    public ModelMapper objectMapper() {
        ModelMapper modelMapper = new ModelMapper();
        modelMapper.getConfiguration()
                .setPropertyCondition(Conditions.isNotNull())
                // Solo nombres idénticos: la estrategia por defecto llega a copiar categoryId en productId
                .setMatchingStrategy(MatchingStrategies.STRICT);
        return modelMapper;
    }
}
