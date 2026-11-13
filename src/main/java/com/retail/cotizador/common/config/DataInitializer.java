package com.retail.cotizador.common.config;

import com.retail.cotizador.clientes.entity.Cliente;
import com.retail.cotizador.clientes.repository.ClienteRepository;
import com.retail.cotizador.empresas.entity.Empresa;
import com.retail.cotizador.empresas.repository.EmpresaRepository;
import com.retail.cotizador.equipos.entity.Equipo;
import com.retail.cotizador.equipos.repository.EquipoRepository;
import com.retail.cotizador.sucursales.entity.Sucursal;
import com.retail.cotizador.sucursales.repository.SucursalRepository;
import com.retail.cotizador.usuarios.entity.Usuario;
import com.retail.cotizador.usuarios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;

import com.retail.cotizador.cotizaciones.repository.CotizacionRepository;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final EmpresaRepository empresaRepository;
    private final SucursalRepository sucursalRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final EquipoRepository equipoRepository;
    private final CotizacionRepository cotizacionRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.retail.cotizador.rbac.service.RbacService rbacService;

    @Override
    public void run(String... args) {
        rbacService.inicializarPermisosSiNoExisten();
        inicializarEmpresas();
        inicializarSucursales();
        inicializarUsuarios();
        inicializarClientes();
        inicializarEquipos();
        asegurarSucursalEnRegistrosExistentes();
        asegurarEmpresaEnRegistrosExistentes();
    }

    private void inicializarEmpresas() {
        if (empresaRepository.count() == 0) {
            log.info("Cargando empresa principal inicial...");
            Empresa empresa = Empresa.builder()
                    .nombre("Retail El Salvador")
                    .razonSocial("RETAIL EL SALVADOR S.A. DE C.V.")
                    .nit("0511-210820-102-0")
                    .telefono("2263-2899")
                    .correo("ventas.sv@retail.com.gt")
                    .direccion("Condominio Altos del Paseo, Local N33, Colonia Escalon")
                    .activo(true)
                    .build();
            empresaRepository.save(empresa);
        }
    }

    private void inicializarSucursales() {
        Long defaultEmpresaId = empresaRepository.findAll().stream().findFirst().map(Empresa::getId).orElse(1L);
        if (sucursalRepository.count() == 0) {
            log.info("Cargando sucursales iniciales...");
            Sucursal sucursal1 = Sucursal.builder()
                    .codigo("SUC_SV")
                    .nombre("Retail El Salvador")
                    .razonSocial("RETAIL EL SALVADOR S.A. DE C.V.")
                    .nombreComercial("RETAIL EL SALVADOR")
                    .direccion("Condominio Altos del Paseo, Local N33, Colonia Escalon")
                    .telefono("2263-2899")
                    .correo("ventas.sv@retail.com.gt")
                    .prefijoCotizacion("COT_SV")
                    .nombreFirmante("ING. ERICK RAMIREZ")
                    .cargoFirmante("GERENTE GENERAL")
                    .formaPagoPredeterminada("Crédito 30 días, Transferencia Bancaria o Cheque")
                    .notaPredeterminada("** IMPORTANTE ** Tiempos de entrega y precios, podrían estar sujetos a cambios en inventario")
                    .empresaId(defaultEmpresaId)
                    .activo(true)
                    .build();
            sucursalRepository.save(sucursal1);
        }

        // Asegurar configuración en sucursales existentes
        sucursalRepository.findAll().forEach(suc -> {
            boolean mod = false;
            if (suc.getPorcentajeIva() == null) {
                suc.setPorcentajeIva(new BigDecimal("13.00"));
                mod = true;
            }
            if (suc.getMonedaCodigo() == null || suc.getMonedaCodigo().isBlank()) {
                suc.setMonedaCodigo("USD");
                mod = true;
            }
            if (suc.getMonedaSimbolo() == null || suc.getMonedaSimbolo().isBlank()) {
                suc.setMonedaSimbolo("$");
                mod = true;
            }
            if (suc.getMonedaNombre() == null || suc.getMonedaNombre().isBlank()) {
                suc.setMonedaNombre("DOLARES");
                mod = true;
            }
            if (suc.getDiasValidezCotizacion() == null) {
                suc.setDiasValidezCotizacion(15);
                mod = true;
            }
            if (suc.getTiempoEntregaPredeterminado() == null || suc.getTiempoEntregaPredeterminado().isBlank()) {
                suc.setTiempoEntregaPredeterminado("De 5 a 6 semanas");
                mod = true;
            }
            if (suc.getGarantiaPredeterminada() == null || suc.getGarantiaPredeterminada().isBlank()) {
                suc.setGarantiaPredeterminada("1 año contra defectos de fábrica");
                mod = true;
            }
            if (suc.getMostrarIvaDesglosado() == null) {
                suc.setMostrarIvaDesglosado(true);
                mod = true;
            }
            if (mod) {
                sucursalRepository.save(suc);
            }
        });
    }

    private void inicializarUsuarios() {
        log.info("Verificando y asegurando credenciales y sucursales de usuarios...");

        // 1. Asegurar Admin Global SaaS (ERAMIREZ) - Sin empresa ni sucursal fija
        usuarioRepository.findByUsername("LVASQUEZ").ifPresentOrElse(u -> {
            boolean mod = false;
            if (u.getPassword() == null || !u.getPassword().startsWith("$2a$")) {
                u.setPassword(passwordEncoder.encode("admin123"));
                mod = true;
            }
            if (u.getSucursalId() != null) {
                u.setSucursalId(null);
                mod = true;
            }
            if (u.getEmpresaId() != null) {
                u.setEmpresaId(null);
                mod = true;
            }
            if (!"ROLE_ADMIN".equals(u.getRol())) {
                u.setRol("ROLE_ADMIN");
                mod = true;
            }
            if (mod) usuarioRepository.save(u);
        }, () -> {
            usuarioRepository.save(Usuario.builder()
                    .username("LVASQUEZ")
                    .password(passwordEncoder.encode("admin123"))
                    .nombreCompleto("Ing. Luis Vásquez")
                    .cargo("Administrador SaaS")
                    .correo("luis.vasquez@retail.com.gt")
                    .rol("ROLE_ADMIN")
                    .empresaId(null)
                    .sucursalId(null)
                    .activo(true)
                    .build());
        });

        // 2. Asegurar Gerente General de Empresa (GGENERAL01)
        Long defaultEmpresaId = empresaRepository.findAll().stream().findFirst().map(Empresa::getId).orElse(1L);
        usuarioRepository.findByUsername("ERAMIREZ").ifPresentOrElse(u -> {
            boolean mod = false;
            if (u.getPassword() == null || !u.getPassword().startsWith("$2a$")) {
                u.setPassword(passwordEncoder.encode("gerente123"));
                mod = true;
            }
            if (u.getEmpresaId() == null) {
                u.setEmpresaId(defaultEmpresaId);
                mod = true;
            }
            if (!"ROLE_GERENTE_GENERAL".equals(u.getRol())) {
                u.setRol("ROLE_GERENTE_GENERAL");
                mod = true;
            }
            if (mod) usuarioRepository.save(u);
        }, () -> {
            usuarioRepository.save(Usuario.builder()
                    .username("ERAMIREZ")
                    .password(passwordEncoder.encode("gerente123"))
                    .nombreCompleto("Ing. Erick Ramírez")
                    .cargo("Gerente General")
                    .correo("gerencia@retail.com.gt")
                    .rol("ROLE_GERENTE_GENERAL")
                    .empresaId(defaultEmpresaId)
                    .sucursalId(null)
                    .activo(true)
                    .build());
        });

        
        // 3. Asegurar Ejecutivo Ventas Matriz (VENTASSR001)
        usuarioRepository.findByUsername("LESQUIVEL").ifPresentOrElse(u -> {
            boolean mod = false;
            if (u.getPassword() == null || !u.getPassword().startsWith("$2a$")) {
                u.setPassword(passwordEncoder.encode("ventas123"));
                mod = true;
            }
            if (u.getSucursalId() == null) {
                u.setSucursalId(1L);
                mod = true;
            }
            if (mod) usuarioRepository.save(u);
        }, () -> {
            usuarioRepository.save(Usuario.builder()
                    .username("LESQUIVEL")
                    .password(passwordEncoder.encode("ventas123"))
                    .nombreCompleto("Lily Esquivel")
                    .cargo("Ejecutivo de Ventas")
                    .correo("ventas.sv@retail.com.gt")
                    .rol("ROLE_VENTAS")
                    .sucursalId(1L)
                    .activo(true)
                    .build());
        });

       
        // 5. Asegurar y migrar roles y accesos de usuarios existentes
        usuarioRepository.findAll().forEach(u -> {
            boolean mod = false;
            if (u.getPassword() == null || !u.getPassword().startsWith("$2a$")) {
                u.setPassword(passwordEncoder.encode("123456"));
                mod = true;
            }
            // Migrar ROLE_GERENTE histórico
            if ("ROLE_GERENTE".equals(u.getRol())) {
                String cargo = u.getCargo() != null ? u.getCargo().toUpperCase() : "";
                if (cargo.contains("SUCURSAL") || cargo.contains("SEDE")) {
                    u.setRol("ROLE_GERENTE_SUCURSAL");
                } else {
                    u.setRol("ROLE_GERENTE_GENERAL");
                }
                mod = true;
            }
            // Si es ROLE_ADMIN, nunca debe tener empresaId ni sucursalId fijados
            if ("ROLE_ADMIN".equals(u.getRol())) {
                if (u.getSucursalId() != null) {
                    u.setSucursalId(null);
                    mod = true;
                }
                if (u.getEmpresaId() != null) {
                    u.setEmpresaId(null);
                    mod = true;
                }
            } else if (!"ROLE_GERENTE_GENERAL".equals(u.getRol())) {
                // Solo asignar sede por defecto a roles subordinados de sede (Gerente de Sede o Ventas)
                if (u.getSucursalId() == null) {
                    u.setSucursalId(1L);
                    mod = true;
                }
            }
            if (mod) usuarioRepository.save(u);
        });
    }

    private void inicializarClientes() {
        boolean sucursal1TieneClientes = clienteRepository.findAll().stream()
                .anyMatch(c -> Long.valueOf(1L).equals(c.getSucursalId()));
        if (!sucursal1TieneClientes) {
            log.info("Cargando clientes iniciales para Sucursal...");
            clienteRepository.saveAll(List.of(
                    Cliente.builder()
                            .razonSocial("ALIMENTOS Y TURISMO SA DE CV")
                            .nombreComercial("PREMIUM RESTAURANTS")
                            .contactoPrincipal("Tania Argueta")
                            .telefono("2263-0000")
                            .correo("compras@premiumrestaurants.com")
                            .direccion("San Salvador, El Salvador")
                            .sucursalId(1L)
                            .activo(true)
                            .build(),
                    Cliente.builder()
                            .razonSocial("SUPERMERCADOS DE CENTROAMERICA SA DE CV")
                            .nombreComercial("SUPER SELECTOS")
                            .contactoPrincipal("Carlos Mendoza")
                            .telefono("2288-5500")
                            .correo("adquisiciones@selectos.com.sv")
                            .direccion("Antiguo Cuscatlán, La Libertad")
                            .sucursalId(1L)
                            .activo(true)
                            .build(),
                    Cliente.builder()
                            .razonSocial("DISTRIBUIDORA FARMACEUTICA SV SA DE CV")
                            .nombreComercial("FARMACIAS ECONOMICAS")
                            .contactoPrincipal("Lic. Roberto Gómez")
                            .telefono("2244-1122")
                            .correo("compras@farmaciaseconomicas.com.sv")
                            .direccion("San Salvador, El Salvador")
                            .sucursalId(1L)
                            .activo(true)
                            .build()
            ));
        }

    }

    private void inicializarEquipos() {
        boolean sucursal1TieneEquipos = equipoRepository.findAll().stream()
                .anyMatch(e -> Long.valueOf(1L).equals(e.getSucursalId()));
        if (!sucursal1TieneEquipos) {
            log.info("Cargando catálogo maestro inicial de equipos para Sucursal 1 (Matriz)...");
            equipoRepository.saveAll(List.of(
                    Equipo.builder()
                            .descripcion("IMPRESORA DE TARJETAS ZEBRA ZC300 DUAL")
                            .partNumber("ZCD-800300-250LA")
                            .caracteristicas("• Sublimación directa a tarjeta\n• Impresión doble cara automática\n• Resolución 300 dpi\n• Conectividad USB y Ethernet")
                            .precioReferencial(new BigDecimal("1250.00"))
                            .tiempoEntregaPredeterminado("De 5 a 6 semanas")
                            .categoria("Impresoras de Tarjetas")
                            .sucursalId(1L)
                            .activo(true)
                            .build(),
                    Equipo.builder()
                            .descripcion("IMPRESORA TERMICA INDUSTRIAL ZEBRA ZT411")
                            .partNumber("ZT41142-T010000Z")
                            .caracteristicas("• Impresión térmica directa y transferencia térmica\n• Ancho de impresión 4 pulgadas\n• Resolución 203 dpi\n• Pantalla táctil a color de 4.3 pulgadas\n• Puertos USB, Serial, Ethernet y Bluetooth")
                            .precioReferencial(new BigDecimal("1650.00"))
                            .tiempoEntregaPredeterminado("De 4 a 5 semanas")
                            .categoria("Impresoras Térmicas")
                            .sucursalId(1L)
                            .activo(true)
                            .build(),
                    Equipo.builder()
                            .descripcion("TERMINAL PUNTO DE VENTA TOUCH ELO 15E3")
                            .partNumber("E001463")
                            .caracteristicas("• Pantalla táctil de 15.6 pulgadas antirreflejo\n• Procesador Intel Celeron J1900 Quad-Core\n• Memoria RAM 4GB DDR3L\n• Disco de estado sólido 128GB SSD\n• Sellado contra derrames y polvo")
                            .precioReferencial(new BigDecimal("890.00"))
                            .tiempoEntregaPredeterminado("De 3 a 4 semanas")
                            .categoria("Terminales POS")
                            .sucursalId(1L)
                            .activo(true)
                            .build(),
                    Equipo.builder()
                            .descripcion("LECTOR DE CODIGO DE BARRAS 2D DATALOGIC QUICKSCAN QD2500")
                            .partNumber("QD2590-BKK1S")
                            .caracteristicas("• Tecnología de lectura óptica 2D Imager\n• Lectura de códigos 1D y 2D en pantallas de celulares\n• Puntero LED azul de alta precisión\n• Conectividad USB Plug & Play")
                            .precioReferencial(new BigDecimal("185.00"))
                            .tiempoEntregaPredeterminado("Stock Inmediato")
                            .categoria("Lectores de Código de Barras")
                            .sucursalId(1L)
                            .activo(true)
                            .build(),
                    Equipo.builder()
                            .descripcion("COMPUTADORA MOVIL INDUSTRIAL HONEYWELL SCANPAL EDA52")
                            .partNumber("EDA52-111-E2101RK")
                            .caracteristicas("• Sistema Operativo Android 11 actualizable\n• Pantalla táctil Gorilla Glass de 5.5 pulgadas\n• Motor de escaneo 2D Honeywell S0703 integrado\n• Batería de 4500 mAh de larga duración\n• Conectividad Wi-Fi, 4G LTE y Bluetooth 5.1")
                            .precioReferencial(new BigDecimal("750.00"))
                            .tiempoEntregaPredeterminado("De 4 a 6 semanas")
                            .categoria("Computadoras Móviles")
                            .sucursalId(1L)
                            .activo(true)
                            .build()
            ));
        }

    }

    private void asegurarSucursalEnRegistrosExistentes() {
        clienteRepository.findAll().forEach(c -> {
            if (c.getSucursalId() == null) {
                c.setSucursalId(1L);
                clienteRepository.save(c);
            }
        });
        equipoRepository.findAll().forEach(e -> {
            if (e.getSucursalId() == null) {
                e.setSucursalId(1L);
                equipoRepository.save(e);
            }
        });
    }

    private void asegurarEmpresaEnRegistrosExistentes() {
        Long defaultEmpresaId = empresaRepository.findAll().stream().findFirst().map(Empresa::getId).orElse(1L);
        sucursalRepository.findAll().forEach(s -> {
            if (s.getEmpresaId() == null) {
                s.setEmpresaId(defaultEmpresaId);
                sucursalRepository.save(s);
            }
        });
        usuarioRepository.findAll().forEach(u -> {
            if ("ROLE_ADMIN".equals(u.getRol())) {
                if (u.getEmpresaId() != null || u.getSucursalId() != null) {
                    u.setEmpresaId(null);
                    u.setSucursalId(null);
                    usuarioRepository.save(u);
                }
            } else if (u.getEmpresaId() == null) {
                u.setEmpresaId(defaultEmpresaId);
                usuarioRepository.save(u);
            }
        });
        clienteRepository.findAll().forEach(c -> {
            if (c.getEmpresaId() == null) {
                Long empId = defaultEmpresaId;
                if (c.getSucursalId() != null) {
                    empId = sucursalRepository.findById(c.getSucursalId())
                            .map(Sucursal::getEmpresaId)
                            .orElse(defaultEmpresaId);
                }
                c.setEmpresaId(empId);
                clienteRepository.save(c);
            }
        });
        equipoRepository.findAll().forEach(e -> {
            if (e.getEmpresaId() == null) {
                Long empId = defaultEmpresaId;
                if (e.getSucursalId() != null) {
                    empId = sucursalRepository.findById(e.getSucursalId())
                            .map(Sucursal::getEmpresaId)
                            .orElse(defaultEmpresaId);
                }
                e.setEmpresaId(empId);
                equipoRepository.save(e);
            }
        });
        cotizacionRepository.findAll().forEach(cot -> {
            if (cot.getEmpresaId() == null) {
                Long empId = defaultEmpresaId;
                if (cot.getSucursalId() != null) {
                    empId = sucursalRepository.findById(cot.getSucursalId())
                            .map(Sucursal::getEmpresaId)
                            .orElse(defaultEmpresaId);
                }
                cot.setEmpresaId(empId);
                cotizacionRepository.save(cot);
            }
        });
    }
}
