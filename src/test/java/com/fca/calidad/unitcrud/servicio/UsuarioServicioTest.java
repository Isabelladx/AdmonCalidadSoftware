package com.fca.calidad.unitcrud.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import com.fca.calidad.unitcrud.dao.IDAOUsuario;
import com.fca.calidad.unitcrud.modelo.Usuario;

@ExtendWith(MockitoExtension.class)
public class UsuarioServicioTest {

    @Mock
    private IDAOUsuario dao;

    private UsuarioServicio usuarioServicio;

    // HashMap que simula la base de datos
    private Map<Integer, Usuario> baseDatos;

    @BeforeEach
    public void setUp() {
        usuarioServicio = new UsuarioServicio(dao);
        baseDatos = new HashMap<>();
    }

    @Test
    public void testCreateUserCaminoFeliz() {
        // Arrange: Datos de entrada válidos para el camino feliz
        String nombre = "Juan Perez";
        String email = "juan@correo.com";
        String password = "password123";

        // Simulación: findUserByEmail busca en nuestro HashMap simulado
        when(dao.findUserByEmail(anyString())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                String emailBuscado = invocation.getArgument(0);
                for (Usuario u : baseDatos.values()) {
                    if (u.getEmail().equals(emailBuscado)) {
                        return u;
                    }
                }
                return null; // No existe previamente
            }
        });

        // Simulación: save guarda el usuario en el HashMap asignándole un ID
        // autoincremental
        when(dao.save(any(Usuario.class))).thenAnswer(new Answer<Integer>() {
            int idContador = 1;

            @Override
            public Integer answer(InvocationOnMock invocation) throws Throwable {
                Usuario usuarioAGuardar = invocation.getArgument(0);
                int nuevoId = idContador++;
                usuarioAGuardar.setId(nuevoId);
                baseDatos.put(nuevoId, usuarioAGuardar);
                return nuevoId;
            }
        });

        // Act: Ejecutar el método a probar
        Usuario usuarioCreado = usuarioServicio.createUser(nombre, email, password);

        // Assert: Verificaciones con AssertJ
        // 1. El objeto retornado no es nulo y contiene los valores esperados
        assertThat(usuarioCreado).isNotNull();
        assertThat(usuarioCreado.getId()).isEqualTo(1);
        assertThat(usuarioCreado.getNombre()).isEqualTo(nombre);
        assertThat(usuarioCreado.getEmail()).isEqualTo(email);
        assertThat(usuarioCreado.getPassword()).isEqualTo(password);

        // 2. Verificar que el usuario se guardó en el HashMap (base de datos simulada)
        assertThat(baseDatos).hasSize(1);
        assertThat(baseDatos).containsKey(usuarioCreado.getId());
        assertThat(baseDatos.get(usuarioCreado.getId())).isEqualTo(usuarioCreado);

        // 3. Verificar que se invocaron los métodos correspondientes en el DAO
        verify(dao).findUserByEmail(email);
        verify(dao).save(any(Usuario.class));
    }

    @Test
    public void testCreateUserEmailYaExiste() {
        // Arrange: Pre-cargamos un usuario existente en la base de datos simulada
        // (HashMap)
        String email = "juan@correo.com";
        Usuario usuarioExistente = new Usuario("Juan Original", email, "password123", 10);
        baseDatos.put(10, usuarioExistente);

        // Simulación: findUserByEmail busca en el HashMap y encuentra a
        // usuarioExistente
        when(dao.findUserByEmail(anyString())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                String emailBuscado = invocation.getArgument(0);
                for (Usuario u : baseDatos.values()) {
                    if (u.getEmail().equals(emailBuscado)) {
                        return u;
                    }
                }
                return null;
            }
        });

        // Act: Intentamos crear un usuario con el mismo email ya registrado
        Usuario resultado = usuarioServicio.createUser("Juan Nuevo", email, "otraPassword123");

        // Assert: Verificaciones con AssertJ
        // 1. Debe retornar el usuario que ya existía (sin sobreescribir sus datos)
        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(10);
        assertThat(resultado.getNombre()).isEqualTo("Juan Original");
        assertThat(resultado.getEmail()).isEqualTo(email);

        // 2. La base de datos simulada no debe haber crecido ni duplicado el registro
        assertThat(baseDatos).hasSize(1);
        assertThat(baseDatos.get(10)).isEqualTo(usuarioExistente);

        // 3. Verificar que se buscó por correo pero NUNCA se llamó a save()
        verify(dao).findUserByEmail(email);
        verify(dao, never()).save(any(Usuario.class));
    }

    @Test
    public void testDeleteUserCaminoFeliz() {
        // Arrange: Pre-cargamos dos usuarios en la base de datos simulada (HashMap)
        Usuario u1 = new Usuario("Juan Perez", "juan@correo.com", "password123", 1);
        Usuario u2 = new Usuario("Maria Lopez", "maria@correo.com", "password456", 2);
        baseDatos.put(1, u1);
        baseDatos.put(2, u2);
        int tamanoInicial = baseDatos.size(); // 2

        // Simulación: findById busca y retorna el usuario del HashMap
        when(dao.findById(anyInt())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                int idBuscado = invocation.getArgument(0);
                return baseDatos.get(idBuscado);
            }
        });

        // Simulación: deleteById elimina el usuario del HashMap y retorna true si se
        // eliminó
        when(dao.deleteById(anyInt())).thenAnswer(new Answer<Boolean>() {
            @Override
            public Boolean answer(InvocationOnMock invocation) throws Throwable {
                int idAEliminar = invocation.getArgument(0);
                Usuario eliminado = baseDatos.remove(idAEliminar);
                return eliminado != null;
            }
        });

        // Act: Eliminamos al usuario con id 1
        boolean resultado = usuarioServicio.deleteUser(1);

        // Assert: Verificaciones con AssertJ
        // 1. Comprobar que el método retornó true
        assertThat(resultado).isTrue();

        // 2. Comprobar que el tamaño de la base de datos se redujo en 1
        assertThat(baseDatos).hasSize(tamanoInicial - 1);
        assertThat(baseDatos).doesNotContainKey(1);
        assertThat(baseDatos).containsKey(2);

        // 3. Verificar que se invocaron los métodos en el DAO
        verify(dao).findById(1);
        verify(dao).deleteById(1);
    }

    @Test
    public void testDeleteUserIdInexistente() {
        // Arrange: Pre-cargamos un usuario en la base de datos simulada (HashMap)
        Usuario u1 = new Usuario("Juan Perez", "juan@correo.com", "password123", 1);
        baseDatos.put(1, u1);
        int tamanoInicial = baseDatos.size(); // 1 usuario en la base de datos

        // Simulación: findById busca en el HashMap (si no existe, retorna null)
        when(dao.findById(anyInt())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                int idBuscado = invocation.getArgument(0);
                return baseDatos.get(idBuscado);
            }
        });

        // Act: Intentamos eliminar un usuario con un ID que NO existe en la base de
        // datos
        int idInexistente = 999;
        boolean resultado = usuarioServicio.deleteUser(idInexistente);

        // Assert: Verificaciones con AssertJ
        // 1. Debe retornar false indicando que no se pudo eliminar
        assertThat(resultado).isFalse();

        // 2. Comprobar que el tamaño de la base de datos NO disminuyó (se mantiene
        // intacto)
        assertThat(baseDatos).hasSize(tamanoInicial);
        assertThat(baseDatos).containsKey(1);
        assertThat(baseDatos).doesNotContainKey(idInexistente);

        // 3. Verificaciones en el DAO:
        // Se consultó findById para verificar la existencia, pero NUNCA se invocó
        // deleteById
        verify(dao).findById(idInexistente);
        verify(dao, never()).deleteById(anyInt());
    }

    @Test
    public void testUpdateUserCaminoFeliz() {
        // Arrange: Simulación de métodos del DAO usando when-thenAnswer sobre baseDatos
        // (HashMap)

        // 1. Simulación para findUserByEmail (usado internamente por createUser)
        when(dao.findUserByEmail(anyString())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                String emailBuscado = invocation.getArgument(0);
                for (Usuario u : baseDatos.values()) {
                    if (u.getEmail().equals(emailBuscado)) {
                        return u;
                    }
                }
                return null;
            }
        });

        // 2. Simulación para save (usado internamente por createUser)
        when(dao.save(any(Usuario.class))).thenAnswer(new Answer<Integer>() {
            int idContador = 1;

            @Override
            public Integer answer(InvocationOnMock invocation) throws Throwable {
                Usuario usuarioAGuardar = invocation.getArgument(0);
                int nuevoId = idContador++;
                usuarioAGuardar.setId(nuevoId);
                baseDatos.put(nuevoId, usuarioAGuardar);
                return nuevoId;
            }
        });

        // 3. Simulación para findById (usado por updateUser)
        when(dao.findById(anyInt())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                int idBuscado = invocation.getArgument(0);
                return baseDatos.get(idBuscado);
            }
        });

        // 4. Simulación para update (usado por updateUser)
        when(dao.update(any(Usuario.class))).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                Usuario usuarioActualizado = invocation.getArgument(0);
                baseDatos.put(usuarioActualizado.getId(), usuarioActualizado);
                return usuarioActualizado;
            }
        });

        // Crear el propio usuario mediante el método createUser del servicio (sin
        // reutilizar registros previos)
        Usuario usuarioCreado = usuarioServicio.createUser("Carlos Mendoza", "carlos@correo.com", "password123");
        assertThat(usuarioCreado).isNotNull();
        int idGenerado = usuarioCreado.getId();

        // Datos con los cambios a aplicar (nuevo nombre y nueva contraseña válida de
        // 8-16 caracteres)
        Usuario usuarioConCambios = new Usuario("Carlos Actualizado", "carlos@correo.com", "nuevaPass123", idGenerado);

        // Act: Ejecutar el método updateUser
        Usuario resultado = usuarioServicio.updateUser(usuarioConCambios);

        // Assert:
        // 1. El objeto retornado por updateUser contiene los valores actualizados
        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(idGenerado);
        assertThat(resultado.getNombre()).isEqualTo("Carlos Actualizado");
        assertThat(resultado.getPassword()).isEqualTo("nuevaPass123");
        assertThat(resultado.getEmail()).isEqualTo("carlos@correo.com"); // El correo no cambia

        // 2. Verificar que los cambios se reflejan directamente en la base de datos
        // (HashMap)
        Usuario usuarioEnBD = baseDatos.get(idGenerado);
        assertThat(usuarioEnBD).isNotNull();
        assertThat(usuarioEnBD.getNombre()).isEqualTo("Carlos Actualizado");
        assertThat(usuarioEnBD.getPassword()).isEqualTo("nuevaPass123");
        assertThat(usuarioEnBD.getEmail()).isEqualTo("carlos@correo.com");

        // 3. Verificaciones de llamadas al DAO
        verify(dao).save(any(Usuario.class));
        verify(dao).findById(idGenerado);
        verify(dao).update(any(Usuario.class));
    }

    @Test
    public void testUpdateUserIdIncorrecto() {
        // Arrange: Pre-cargamos un usuario válido en la base de datos simulada
        // (HashMap)
        Usuario usuarioExistente = new Usuario("Maria Lopez", "maria@correo.com", "password123", 1);
        baseDatos.put(1, usuarioExistente);
        int tamanoInicial = baseDatos.size(); // 1 usuario existente

        // Simulación: findById busca en el HashMap (si el id no existe, retorna null)
        when(dao.findById(anyInt())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                int idBuscado = invocation.getArgument(0);
                return baseDatos.get(idBuscado);
            }
        });

        // Intentamos actualizar con un ID incorrecto que NO existe en la base de datos
        int idIncorrecto = 999;
        Usuario usuarioConIdIncorrecto = new Usuario("Maria Modificada", "maria@correo.com", "nuevaPass123",
                idIncorrecto);

        // Act & Assert:
        // 1. Debe lanzar IllegalArgumentException indicando que no existe un usuario
        // con ese id
        assertThatThrownBy(() -> usuarioServicio.updateUser(usuarioConIdIncorrecto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No existe un usuario con id: " + idIncorrecto);

        // 2. Validar que la base de datos (HashMap) no fue modificada:
        // - El tamaño se mantiene intacto
        assertThat(baseDatos).hasSize(tamanoInicial);
        // - El ID incorrecto no existe en la base de datos
        assertThat(baseDatos).doesNotContainKey(idIncorrecto);
        // - El registro existente en la base de datos no fue alterado
        Usuario usuarioOriginal = baseDatos.get(1);
        assertThat(usuarioOriginal.getNombre()).isEqualTo("Maria Lopez");
        assertThat(usuarioOriginal.getPassword()).isEqualTo("password123");

        // 3. Verificaciones en el DAO:
        // Se consultó findById para verificar la existencia del usuario, pero NUNCA se
        // invocó update()
        verify(dao).findById(idIncorrecto);
        verify(dao, never()).update(any(Usuario.class));
    }

    @Test
    public void testFindAllUsersCaminoFeliz() {
        // Arrange: Pre-cargamos varios usuarios en la base de datos simulada (HashMap)
        Usuario u1 = new Usuario("Juan Perez", "juan@correo.com", "password123", 1);
        Usuario u2 = new Usuario("Maria Lopez", "maria@correo.com", "password456", 2);
        Usuario u3 = new Usuario("Carlos Gomez", "carlos@correo.com", "password789", 3);
        baseDatos.put(1, u1);
        baseDatos.put(2, u2);
        baseDatos.put(3, u3);

        // Simulación: findAll retorna una lista con todos los usuarios del HashMap
        // simulado
        when(dao.findAll()).thenAnswer(new Answer<List<Usuario>>() {
            @Override
            public List<Usuario> answer(InvocationOnMock invocation) throws Throwable {
                return new ArrayList<>(baseDatos.values());
            }
        });

        // Act: Llamar al método findAllUsers
        List<Usuario> listaResultado = usuarioServicio.findAllUsers();

        // Assert: Verificaciones con AssertJ reflejadas en la misma lista
        // 1. La lista no es nula y no está vacía
        assertThat(listaResultado).isNotNull().isNotEmpty();

        // 2. Comprobar que el tamaño de la lista obtenida coincide exactamente con la
        // base de datos
        assertThat(listaResultado).hasSize(baseDatos.size());

        // 3. Comprobar que la lista contiene exactamente los usuarios de la base de
        // datos
        assertThat(listaResultado).containsExactlyInAnyOrder(u1, u2, u3);
        assertThat(listaResultado).containsExactlyInAnyOrderElementsOf(baseDatos.values());

        // 4. Verificar que los atributos (nombres y correos) se reflejan correctamente
        // en la lista
        assertThat(listaResultado)
                .extracting(Usuario::getEmail)
                .containsExactlyInAnyOrder("juan@correo.com", "maria@correo.com", "carlos@correo.com");

        // 5. Verificar que se invocó el método findAll en el DAO
        verify(dao).findAll();
    }

    @Test
    public void testFindAllUsersSinUsuariosRegistrados() {
        // Arrange: La base de datos simulada (HashMap) está vacía (0 usuarios
        // registrados)
        // baseDatos se inicializa vacía en el setUp()
        int tamanoEsperado = baseDatos.size(); // 0

        // Simulación: findAll retorna la lista construida desde el HashMap vacío
        when(dao.findAll()).thenAnswer(new Answer<List<Usuario>>() {
            @Override
            public List<Usuario> answer(InvocationOnMock invocation) throws Throwable {
                return new ArrayList<>(baseDatos.values());
            }
        });

        // Act: Ejecutar el método findAllUsers
        List<Usuario> listaResultado = usuarioServicio.findAllUsers();

        // Assert: Verificaciones con AssertJ reflejadas en la misma lista
        // 1. La lista nunca debe ser null (garantía del método)
        assertThat(listaResultado).isNotNull();

        // 2. Comprobar que la lista está vacía
        assertThat(listaResultado).isEmpty();

        // 3. Comprobar que el tamaño de la lista es 0 y coincide exactamente con el
        // tamaño de la base de datos
        assertThat(listaResultado).hasSize(0);
        assertThat(listaResultado).hasSize(tamanoEsperado);

        // 4. Verificar que se invocó el método findAll en el DAO
        verify(dao).findAll();
    }

    @Test
    public void testFindUserByEmailCaminoFeliz() {
        // Arrange: Insertar un usuario de prueba en la base de datos simulada (HashMap)
        int idEsperado = 1;
        String emailBuscado = "ana@correo.com";
        Usuario usuarioDePrueba = new Usuario("Ana Garcia", emailBuscado, "password123", idEsperado);
        baseDatos.put(idEsperado, usuarioDePrueba);

        // Simulación: findUserByEmail busca en el HashMap y retorna el usuario si
        // coincide el correo
        when(dao.findUserByEmail(anyString())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                String email = invocation.getArgument(0);
                for (Usuario u : baseDatos.values()) {
                    if (u.getEmail().equals(email)) {
                        return u;
                    }
                }
                return null;
            }
        });

        // Act: Buscar al usuario por su correo a través del servicio
        Usuario resultado = usuarioServicio.findUserByEmail(emailBuscado);

        // Assert: Verificaciones con AssertJ
        // 1. Verificar que el resultado no sea null
        assertThat(resultado).isNotNull();

        // 2. Verificar que el id coincida
        assertThat(resultado.getId()).isEqualTo(idEsperado);

        // 3. Verificar que el correo coincida
        assertThat(resultado.getEmail()).isEqualTo(emailBuscado);

        // 4. Verificaciones adicionales de integridad y llamada al DAO
        assertThat(resultado.getNombre()).isEqualTo("Ana Garcia");
        verify(dao).findUserByEmail(emailBuscado);
    }

    @Test
    public void testFindUserByIdCaminoFeliz() {
        // Arrange: usuario de prueba en la base de datos simulada (HashMap)
        int idBuscado = 1;
        Usuario usuarioDePrueba = new Usuario("Ana Garcia", "ana@correo.com", "password123", idBuscado);
        baseDatos.put(idBuscado, usuarioDePrueba);

        when(dao.findById(anyInt())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                int id = invocation.getArgument(0);
                return baseDatos.get(id);
            }
        });

        // Act
        Usuario resultado = usuarioServicio.findUserById(idBuscado);

        // Assert
        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isEqualTo(idBuscado);
        assertThat(resultado.getNombre()).isEqualTo("Ana Garcia");
        assertThat(resultado.getEmail()).isEqualTo("ana@correo.com");
        verify(dao).findById(idBuscado);
    }

    @Test
    public void testFindUserByEmailNoExiste() {
        // Arrange: Pre-cargamos un usuario con un correo diferente en la base de datos
        // simulada (HashMap)
        Usuario usuarioExistente = new Usuario("Ana Garcia", "ana@correo.com", "password123", 1);
        baseDatos.put(1, usuarioExistente);

        // Simulación: findUserByEmail busca en el HashMap; si no coincide, retorna null
        when(dao.findUserByEmail(anyString())).thenAnswer(new Answer<Usuario>() {
            @Override
            public Usuario answer(InvocationOnMock invocation) throws Throwable {
                String email = invocation.getArgument(0);
                for (Usuario u : baseDatos.values()) {
                    if (u.getEmail().equals(email)) {
                        return u;
                    }
                }
                return null;
            }
        });

        // Act: Buscamos un correo que NO existe en la base de datos
        String emailInexistente = "noexiste@correo.com";
        Usuario resultado = usuarioServicio.findUserByEmail(emailInexistente);

        // Assert: Verificación reflejada en el valor de retorno del método
        // Debe ser null al no existir un usuario registrado con ese correo
        assertThat(resultado).isNull();

        // Verificación de invocación en el DAO
        verify(dao).findUserByEmail(emailInexistente);
    }
}
