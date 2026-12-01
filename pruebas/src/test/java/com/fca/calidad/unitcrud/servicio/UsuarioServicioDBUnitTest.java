package com.fca.calidad.unitcrud.servicio;

import java.io.InputStream;
import java.util.List;

import org.dbunit.Assertion;
import org.dbunit.DBTestCase;
import org.dbunit.PropertiesBasedJdbcDatabaseTester;
import org.dbunit.database.DatabaseConfig;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.xml.FlatXmlDataSetBuilder;
import org.dbunit.ext.mysql.MySqlDataTypeFactory;
import org.dbunit.ext.mysql.MySqlMetadataHandler;
import org.dbunit.operation.DatabaseOperation;

import com.fca.calidad.unitcrud.dao.DAOUsuarioMySQL;
import com.fca.calidad.unitcrud.dao.IDAOUsuario;
import com.fca.calidad.unitcrud.modelo.Usuario;

/**
 * Prueba de integración para {@link UsuarioServicio} utilizando DBUnit
 * ({@link DBTestCase})
 * contra la base de datos MySQL configurada en {@link DAOUsuarioMySQL}.
 */
public class UsuarioServicioDBUnitTest extends DBTestCase {

    private IDAOUsuario dao;
    private UsuarioServicio usuarioServicio;

    public UsuarioServicioDBUnitTest() {
        super();
        configurarPropiedadesConexion();
    }

    public UsuarioServicioDBUnitTest(String name) {
        super(name);
        configurarPropiedadesConexion();
    }

    private void configurarPropiedadesConexion() {
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_DRIVER_CLASS, "com.mysql.cj.jdbc.Driver");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_CONNECTION_URL,
                "jdbc:mysql://localhost:3307/clase");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_USERNAME, "root");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_PASSWORD, "123456");
        System.setProperty(PropertiesBasedJdbcDatabaseTester.DBUNIT_SCHEMA, "clase");
    }

    @Override
    protected void setUp() throws Exception {
        // super.setUp() ejecuta CLEAN_INSERT con dataset.xml antes de cada prueba
        super.setUp();
        dao = new DAOUsuarioMySQL();
        usuarioServicio = new UsuarioServicio(dao);
    }

    @Override
    protected IDataSet getDataSet() throws Exception {
        InputStream inputStream = getClass().getClassLoader().getResourceAsStream("dataset.xml");
        if (inputStream == null) {
            throw new IllegalStateException("No se encontró el archivo dataset.xml en src/test/resources");
        }
        return new FlatXmlDataSetBuilder().build(inputStream);
    }

    @Override
    protected DatabaseOperation getSetUpOperation() throws Exception {
        return DatabaseOperation.CLEAN_INSERT;
    }

    @Override
    protected DatabaseOperation getTearDownOperation() throws Exception {
        return DatabaseOperation.DELETE_ALL;
    }

    @Override
    protected void setUpDatabaseConfig(DatabaseConfig config) {
        config.setProperty(DatabaseConfig.PROPERTY_DATATYPE_FACTORY, new MySqlDataTypeFactory());
        config.setProperty(DatabaseConfig.PROPERTY_METADATA_HANDLER, new MySqlMetadataHandler());
        config.setProperty(DatabaseConfig.FEATURE_ALLOW_EMPTY_FIELDS, true);
    }

    /**
     * Lee el estado completo de la tabla Usuario mediante DBUnit y cierra la
     * conexión.
     */
    private ITable leerTablaUsuarioActual() throws Exception {
        IDatabaseConnection connection = getConnection();
        try {
            return connection.createDataSet().getTable("Usuario");
        } finally {
            connection.close();
        }
    }

    /**
     * Ejecuta una consulta SQL mediante DBUnit para inspeccionar filas específicas
     * y cierra la conexión.
     */
    private ITable consultarUsuarioPorSql(String sql) throws Exception {
        IDatabaseConnection connection = getConnection();
        try {
            return connection.createQueryTable("Usuario", sql);
        } finally {
            connection.close();
        }
    }

    /**
     * Verifica que la tabla Usuario en MySQL siga idéntica al estado inicial de
     * dataset.xml.
     */
    private void verificarTablaSinCambios() throws Exception {
        ITable tablaEsperada = getDataSet().getTable("Usuario");
        ITable tablaActual = leerTablaUsuarioActual();
        Assertion.assertEquals(tablaEsperada, tablaActual);
    }

    public void testCreateUserCaminoFeliz() throws Exception {
        Usuario creado = usuarioServicio.createUser("Carlos Mendoza", "carlos@correo.com", "password789");

        assertNotNull("El usuario creado no debe ser null", creado);
        assertTrue("El ID generado debe ser mayor a 0", creado.getId() > 0);
        assertEquals("Carlos Mendoza", creado.getNombre());
        assertEquals("carlos@correo.com", creado.getEmail());

        // Verificar directamente en la base de datos mediante DBUnit
        ITable tablaActual = leerTablaUsuarioActual();
        assertEquals(3, tablaActual.getRowCount());

        ITable filaInsertada = consultarUsuarioPorSql(
                "SELECT id, nombre, email, password FROM Usuario WHERE email = 'carlos@correo.com'");
        assertEquals(1, filaInsertada.getRowCount());
        assertEquals("Carlos Mendoza", filaInsertada.getValue(0, "nombre"));
        assertEquals("password789", filaInsertada.getValue(0, "password"));
    }

    public void testCreateUserEmailYaExiste() throws Exception {
        Usuario resultado = usuarioServicio.createUser("Juan Duplicado", "juan@correo.com", "otraPass123");

        assertNotNull(resultado);
        assertEquals(1, resultado.getId());
        assertEquals("Juan Perez", resultado.getNombre());

        verificarTablaSinCambios();
    }

    public void testFindAllUsers() throws Exception {
        List<Usuario> usuarios = usuarioServicio.findAllUsers();

        assertNotNull(usuarios);
        assertEquals(2, usuarios.size());

        ITable tablaActual = leerTablaUsuarioActual();
        assertEquals(tablaActual.getRowCount(), usuarios.size());
    }

    public void testFindUserByEmailExistente() {
        Usuario encontrado = usuarioServicio.findUserByEmail("maria@correo.com");

        assertNotNull(encontrado);
        assertEquals(2, encontrado.getId());
        assertEquals("Maria Lopez", encontrado.getNombre());
        assertEquals("maria@correo.com", encontrado.getEmail());
    }

    public void testFindUserByEmailNoExiste() {
        Usuario encontrado = usuarioServicio.findUserByEmail("inexistente@correo.com");
        assertNull(encontrado);
    }

    public void testFindUserByIdExistente() {
        Usuario encontrado = usuarioServicio.findUserById(1);

        assertNotNull(encontrado);
        assertEquals(1, encontrado.getId());
        assertEquals("Juan Perez", encontrado.getNombre());
    }

    public void testUpdateUserCaminoFeliz() throws Exception {
        Usuario datosActualizados = new Usuario("Juan Actualizado", "juan@correo.com", "nuevaPass123", 1);
        Usuario actualizado = usuarioServicio.updateUser(datosActualizados);

        assertNotNull(actualizado);
        assertEquals(1, actualizado.getId());
        assertEquals("Juan Actualizado", actualizado.getNombre());
        assertEquals("nuevaPass123", actualizado.getPassword());

        // Verificar el cambio en la base de datos mediante DBUnit
        ITable filaActualizada = consultarUsuarioPorSql(
                "SELECT id, nombre, email, password FROM Usuario WHERE id = 1");
        assertEquals(1, filaActualizada.getRowCount());
        assertEquals("Juan Actualizado", filaActualizada.getValue(0, "nombre"));
        assertEquals("nuevaPass123", filaActualizada.getValue(0, "password"));
        assertEquals("juan@correo.com", filaActualizada.getValue(0, "email"));
    }

    public void testUpdateUserIdIncorrecto() throws Exception {
        Usuario datosIncorrectos = new Usuario("Fantasma", "fantasma@correo.com", "password123", 999);

        try {
            usuarioServicio.updateUser(datosIncorrectos);
            fail("Se esperaba IllegalArgumentException cuando el ID no existe");
        } catch (IllegalArgumentException e) {
            assertEquals("No existe un usuario con id: 999", e.getMessage());
        }

        verificarTablaSinCambios();
    }

    public void testDeleteUserCaminoFeliz() throws Exception {
        boolean eliminado = usuarioServicio.deleteUser(2);

        assertTrue("El usuario con id 2 debió eliminarse", eliminado);

        // Verificar en MySQL con DBUnit que solo queda 1 registro (id = 1)
        ITable tablaActual = leerTablaUsuarioActual();
        assertEquals(1, tablaActual.getRowCount());
        assertEquals(1, ((Number) tablaActual.getValue(0, "id")).intValue());
        assertEquals("juan@correo.com", tablaActual.getValue(0, "email"));
    }

    public void testDeleteUserIdInexistente() throws Exception {
        boolean eliminado = usuarioServicio.deleteUser(999);

        assertFalse("No debe eliminar un ID inexistente", eliminado);

        verificarTablaSinCambios();
    }
}
