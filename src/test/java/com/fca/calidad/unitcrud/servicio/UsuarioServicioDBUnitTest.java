package com.fca.calidad.unitcrud.servicio;

import java.io.InputStream;
import java.util.List;

import org.dbunit.Assertion;
import org.dbunit.DBTestCase;
import org.dbunit.PropertiesBasedJdbcDatabaseTester;
import org.dbunit.database.DatabaseConfig;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.Column;
import org.dbunit.dataset.DefaultTable;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.datatype.DataType;
import org.dbunit.dataset.filter.DefaultColumnFilter;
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

    // ---------------------------------------------------------------
    // Utilidades: TODAS las pruebas comparan contra archivos XML
    // ---------------------------------------------------------------

    private ITable leerTablaDesdeXml(String archivoXml) throws Exception {
        InputStream is = getClass().getClassLoader().getResourceAsStream(archivoXml);
        if (is == null) {
            throw new IllegalStateException("No se encontro " + archivoXml + " en src/test/resources");
        }
        return new FlatXmlDataSetBuilder().build(is).getTable("Usuario");
    }

    /** Compara la tabla Usuario de MySQL contra un XML esperado. */
    private void compararBDConXml(String archivoXml, String... columnasExcluidas) throws Exception {
        ITable esperada = leerTablaDesdeXml(archivoXml);
        ITable actual = leerTablaUsuarioActual();
        if (columnasExcluidas.length > 0) {
            esperada = DefaultColumnFilter.excludedColumnsTable(esperada, columnasExcluidas);
            actual = DefaultColumnFilter.excludedColumnsTable(actual, columnasExcluidas);
        }
        Assertion.assertEquals(esperada, actual);
    }

    /**
     * Convierte una lista de Usuario a ITable para poder compararla contra un XML.
     */
    private ITable usuariosATabla(List<Usuario> usuarios) throws Exception {
        Column[] columnas = {
                new Column("id", DataType.UNKNOWN),
                new Column("nombre", DataType.UNKNOWN),
                new Column("email", DataType.UNKNOWN),
                new Column("password", DataType.UNKNOWN) };
        DefaultTable tabla = new DefaultTable("Usuario", columnas);
        for (Usuario u : usuarios) {
            tabla.addRow(new Object[] { String.valueOf(u.getId()), u.getNombre(), u.getEmail(), u.getPassword() });
        }
        return tabla;
    }

    // ---------------------------------------------------------------
    // 1. Crear usuario
    // ---------------------------------------------------------------
    public void testCrearUsuario() throws Exception {
        Usuario creado = usuarioServicio.createUser("Carlos Mendoza", "carlos@correo.com", "password789");
        assertNotNull(creado);

        // El id es autoincremental: se excluye de la comparacion
        compararBDConXml("crearEsperado.xml", "id");
    }

    // ---------------------------------------------------------------
    // 2. Borrar usuario
    // ---------------------------------------------------------------
    public void testBorrarUsuario() throws Exception {
        assertTrue(usuarioServicio.deleteUser(2));

        compararBDConXml("borrarEsperado.xml");
    }

    // ---------------------------------------------------------------
    // 3. Actualizar password
    // ---------------------------------------------------------------
    public void testActualizarPassword() throws Exception {
        // Mismo nombre, solo cambia el password
        Usuario cambios = new Usuario("Juan Perez", "juan@correo.com", "nuevaPass123", 1);
        assertNotNull(usuarioServicio.updateUser(cambios));

        compararBDConXml("actualizarEsperado.xml");
    }

    // ---------------------------------------------------------------
    // 4. Buscar por email
    // ---------------------------------------------------------------
    public void testBuscarPorEmail() throws Exception {
        Usuario encontrado = usuarioServicio.findUserByEmail("maria@correo.com");
        assertNotNull(encontrado);

        // El usuario devuelto coincide con la fila del XML
        Assertion.assertEquals(leerTablaDesdeXml("buscarEmailEsperado.xml"),
                usuariosATabla(java.util.Arrays.asList(encontrado)));
        // y la BD no cambio
        compararBDConXml("dataset.xml");
    }

    // ---------------------------------------------------------------
    // 5. Buscar todos
    // ---------------------------------------------------------------
    public void testBuscarTodos() throws Exception {
        List<Usuario> usuarios = usuarioServicio.findAllUsers();

        // La lista devuelta coincide con dataset.xml
        Assertion.assertEquals(leerTablaDesdeXml("dataset.xml"), usuariosATabla(usuarios));
        // y la BD no cambio
        compararBDConXml("dataset.xml");
    }
}
