package com.agendafacil.web;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.agendafacil.agenda.CancelamentoDeAgendamento;
import com.agendafacil.agenda.ConsultaDeAgendamentos;
import com.agendafacil.agenda.ReservaDeHorario;
import com.agendafacil.error.ErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Agendamentos: criação (RF02), consultas (RF03 e RF05) e cancelamento (RF04).
 *
 * <p>A criação passa por {@link ReservaDeHorario} (decisão 7, proteção contra concorrência), nunca direto
 * pelo serviço transacional.
 *
 * <p>A rota literal {@code /appointments/availability} tem prioridade sobre {@code /appointments/{id}}
 * no Spring MVC, então "availability" nunca é interpretado como id.
 */
@RestController
@RequestMapping("/appointments")
@Tag(name = "Agendamentos", description = "RF02 a RF05")
public class AppointmentController {

    private final ConsultaDeAgendamentos consultas;
    private final ReservaDeHorario reserva;
    private final CancelamentoDeAgendamento cancelamento;

    public AppointmentController(ConsultaDeAgendamentos consultas, ReservaDeHorario reserva,
                                 CancelamentoDeAgendamento cancelamento) {
        this.consultas = consultas;
        this.reserva = reserva;
        this.cancelamento = cancelamento;
    }

    @PostMapping
    @Operation(summary = "Cria um agendamento (RF02)",
            description = """
                    Valida nome e contato (RN01), serviço cadastrado (RN02), data não passada (RN03), \
                    horário de funcionamento (08:00 às 18:00) e conflito com agendamentos ativos de qualquer serviço (RN04; \
                    encostar não é conflito). Só então grava e confirma, na mesma transação (RN07). \
                    Requisições simultâneas para o mesmo horário: só uma é aceita.""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(schema = @Schema(implementation = CreateAppointmentRequest.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.CORPO_CRIACAO)))
    @ApiResponse(responseCode = "201", description = "Agendamento confirmado; cabeçalho Location aponta para ele",
            content = @Content(schema = @Schema(implementation = AppointmentResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.AGENDAMENTO)))
    @ApiResponse(responseCode = "400",
            description = "Campo ausente ou inválido (VALIDATION_ERROR), horário no passado (PAST_DATE) ou fora do funcionamento (OUTSIDE_BUSINESS_HOURS)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples = {
                    @ExampleObject(name = "VALIDATION_ERROR", value = ExemplosOpenApi.ERRO_CAMPO_OBRIGATORIO),
                    @ExampleObject(name = "PAST_DATE", value = ExemplosOpenApi.ERRO_HORARIO_PASSADO),
                    @ExampleObject(name = "OUTSIDE_BUSINESS_HOURS", value = ExemplosOpenApi.ERRO_FORA_DO_HORARIO)}))
    @ApiResponse(responseCode = "404", description = "Serviço inexistente (SERVICE_NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_SERVICO)))
    @ApiResponse(responseCode = "409", description = "Conflito com agendamento ativo (TIME_CONFLICT)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_CONFLITO)))
    @ApiResponse(responseCode = "415", description = "Content-Type diferente de application/json (UNSUPPORTED_MEDIA_TYPE)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_CONTENT_TYPE)))
    @ApiResponse(responseCode = "503", description = "Banco indisponível; nada é gravado",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_BANCO)))
    public ResponseEntity<AppointmentResponse> criar(@Valid @RequestBody CreateAppointmentRequest corpo) {
        AppointmentResponse criado = AppointmentResponse.of(reserva.reservar(corpo.toNovoAgendamento()));
        URI local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(criado.id()).toUri();
        return ResponseEntity.created(local).body(criado);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancela um agendamento (RF04)",
            description = """
                    Muda o status para CANCELLED e registra cancelledAt. Só cancela agendamento existente e ativo (RN05). \
                    O horário volta a ficar disponível (RN06). Cancelar um agendamento cujo horário já passou é permitido.""")
    @ApiResponse(responseCode = "200", description = "Agendamento cancelado",
            content = @Content(schema = @Schema(implementation = AppointmentResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.AGENDAMENTO_CANCELADO)))
    @ApiResponse(responseCode = "400", description = "Id não numérico (VALIDATION_ERROR)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_ID_INVALIDO)))
    @ApiResponse(responseCode = "404", description = "Agendamento inexistente (APPOINTMENT_NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_AGENDAMENTO)))
    @ApiResponse(responseCode = "409", description = "Agendamento já cancelado (ALREADY_CANCELLED)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_JA_CANCELADO)))
    @ApiResponse(responseCode = "503", description = "Banco indisponível; o agendamento continua como estava",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_BANCO)))
    public AppointmentResponse cancelar(@Parameter(description = "Id do agendamento", example = "1") @PathVariable Long id) {
        return AppointmentResponse.of(cancelamento.cancelar(id));
    }

    @GetMapping
    @Operation(summary = "Lista os agendamentos (RF03)",
            description = "Todos os agendamentos, inclusive cancelados, ordenados por startAt e id.")
    @ApiResponse(responseCode = "200", description = "Lista de agendamentos (pode ser vazia)",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = AppointmentResponse.class)),
                    examples = @ExampleObject(value = ExemplosOpenApi.AGENDAMENTOS)))
    @ApiResponse(responseCode = "503", description = "Banco indisponível",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_BANCO)))
    public List<AppointmentResponse> listar() {
        return consultas.listar().stream().map(AppointmentResponse::of).toList();
    }

    @GetMapping("/availability")
    @Operation(summary = "Consulta os horários livres de um serviço numa data (RF05)",
            description = """
                    Candidatos a cada 30 minutos, das 08:00 até o último início cujo fim seja no máximo 18:00. \
                    Um candidato aparece se não conflita com nenhum agendamento ativo (RN04; cancelados não contam, RN06). \
                    Agenda única: agendamentos de qualquer serviço ocupam o horário. \
                    Para a data de hoje, só aparecem candidatos que começam a partir do horário atual.""")
    @ApiResponse(responseCode = "200", description = "Horários livres (a lista pode ser vazia)",
            content = @Content(schema = @Schema(implementation = AvailabilityResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.DISPONIBILIDADE)))
    @ApiResponse(responseCode = "400", description = "Parâmetro ausente ou inválido (VALIDATION_ERROR) ou data passada (PAST_DATE)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class), examples = {
                    @ExampleObject(name = "VALIDATION_ERROR", value = ExemplosOpenApi.ERRO_VALIDACAO),
                    @ExampleObject(name = "PAST_DATE", value = ExemplosOpenApi.ERRO_DATA_PASSADA)}))
    @ApiResponse(responseCode = "404", description = "Serviço inexistente (SERVICE_NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_SERVICO)))
    @ApiResponse(responseCode = "503", description = "Banco indisponível; nenhum horário é informado como livre",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_BANCO)))
    public AvailabilityResponse disponibilidade(
            @Parameter(description = "Id do serviço", example = "1", required = true)
            @RequestParam Long serviceId,
            @Parameter(description = "Data no formato yyyy-MM-dd", example = "2027-03-10", required = true,
                    schema = @Schema(type = "string", format = "date"))
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return AvailabilityResponse.of(consultas.disponibilidade(serviceId, date));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um agendamento (RF03)")
    @ApiResponse(responseCode = "200", description = "Agendamento",
            content = @Content(schema = @Schema(implementation = AppointmentResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.AGENDAMENTO)))
    @ApiResponse(responseCode = "400", description = "Id não numérico (VALIDATION_ERROR)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_ID_INVALIDO)))
    @ApiResponse(responseCode = "404", description = "Agendamento inexistente (APPOINTMENT_NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_AGENDAMENTO)))
    @ApiResponse(responseCode = "503", description = "Banco indisponível",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_BANCO)))
    public AppointmentResponse buscar(@Parameter(description = "Id do agendamento", example = "1") @PathVariable Long id) {
        return AppointmentResponse.of(consultas.buscar(id));
    }
}
