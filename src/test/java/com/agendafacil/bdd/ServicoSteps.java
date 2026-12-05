package com.agendafacil.bdd;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.agendafacil.domain.Service;
import com.agendafacil.repository.ServiceRepository;
import com.agendafacil.support.LimpezaDoBanco;

import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.E;
import io.cucumber.java.pt.Entao;
import io.cucumber.java.pt.Quando;

/** Steps do cenário de exemplo do M1. O passo "Dado que existe o serviço..." e o hook de limpeza também servem aos cenários do M4. */
public class ServicoSteps {

    @Autowired
    private RestTestClient client;

    @Autowired
    private LimpezaDoBanco limpeza;

    @Autowired
    private ServiceRepository serviceRepository;

    private EntityExchangeResult<List<Map<String, Object>>> resposta;

    @Before
    public void limparBanco() {
        limpeza.limpar();
    }

    @Dado("que existe o serviço {string} com duração de {int} minutos")
    public void queExisteOServico(String nome, int duracao) {
        serviceRepository.save(new Service(nome, "Criado pelo cenário", new BigDecimal("50.00"), duracao));
    }

    @Quando("o cliente consulta a lista de serviços")
    public void oClienteConsultaAListaDeServicos() {
        resposta = client.get().uri("/services")
                .exchange()
                .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() { })
                .returnResult();
    }

    @Entao("o sistema deve responder com status {int}")
    public void oSistemaDeveResponderComStatus(int status) {
        assertThat(resposta.getStatus().value()).isEqualTo(status);
    }

    @E("a lista deve conter o serviço {string} com duração de {int} minutos")
    public void aListaDeveConterOServico(String nome, int duracao) {
        assertThat(resposta.getResponseBody())
                .anySatisfy(s -> {
                    assertThat(s.get("name")).isEqualTo(nome);
                    assertThat(s.get("durationMinutes")).isEqualTo(duracao);
                });
    }
}
