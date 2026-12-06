package org.example.service;

import org.example.service.rerank.RerankProvider;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RerankServiceTest {

    private RerankService serviceWith(RerankProvider... providers) {
        RerankService s = new RerankService();
        ReflectionTestUtils.setField(s, "providers", List.of(providers));
        ReflectionTestUtils.setField(s, "enabled", true);
        ReflectionTestUtils.setField(s, "providerName", "dashscope");
        return s;
    }

    @Test
    void dispatchToConfiguredProvider() {
        RerankProvider dash = Mockito.mock(RerankProvider.class);
        Mockito.when(dash.name()).thenReturn("dashscope");
        Mockito.when(dash.available()).thenReturn(true);
        List<RerankService.Scored> expected = List.of(new RerankService.Scored(0, 0.9));
        Mockito.when(dash.rerank("q", List.of("a"), 5)).thenReturn(expected);

        RerankService s = serviceWith(dash);
        assertThat(s.rerank("q", List.of("a"), 5)).isSameAs(expected);
    }

    @Test
    void unavailableProviderThrows() {
        RerankProvider dash = Mockito.mock(RerankProvider.class);
        Mockito.when(dash.name()).thenReturn("dashscope");
        Mockito.when(dash.available()).thenReturn(false);

        RerankService s = serviceWith(dash);
        assertThatThrownBy(() -> s.rerank("q", List.of("a"), 5))
                .isInstanceOf(RerankService.RerankException.class);
    }

    @Test
    void unknownProviderThrows() {
        RerankProvider other = Mockito.mock(RerankProvider.class);
        Mockito.when(other.name()).thenReturn("other");

        RerankService s = serviceWith(other);
        assertThatThrownBy(() -> s.rerank("q", List.of("a"), 5))
                .isInstanceOf(RerankService.RerankException.class);
    }

    @Test
    void disabledThrows() {
        RerankProvider dash = Mockito.mock(RerankProvider.class);
        RerankService s = serviceWith(dash);
        ReflectionTestUtils.setField(s, "enabled", false);

        assertThatThrownBy(() -> s.rerank("q", List.of("a"), 5))
                .isInstanceOf(RerankService.RerankException.class);
    }
}
