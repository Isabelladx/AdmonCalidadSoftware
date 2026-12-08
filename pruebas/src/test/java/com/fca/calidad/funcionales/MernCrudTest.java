package com.fca.calidad.funcionales;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Pruebas funcionales con Selenium 4.54.0 (Chrome) para la aplicación MERN
 * CRUD:
 * https://mern-crud-mpfr.onrender.com/
 *
 * <p>
 * Diseñada para un entorno multiusuario concurrente (Socket.io): cada prueba
 * crea sus propios
 * datos con identificadores únicos, nunca depende de índices de fila ni del
 * conteo global de la
 * tabla, y reintenta lecturas/clics ante re-renderizados en tiempo real.
 */
public class MernCrudTest {

        private static final String BASE_URL = "https://mern-crud-mpfr.onrender.com/";

        private WebDriver driver;
        private WebDriverWait wait;

        @BeforeEach
        public void setUp() {
                ChromeOptions options = new ChromeOptions();
                options.addArguments("--start-maximized");

                driver = new ChromeDriver(options);
                wait = new WebDriverWait(driver, Duration.ofSeconds(45));

                driver.get(BASE_URL);
                // Esperar a que cargue la aplicación React y aparezca el botón "Add New"
                wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[normalize-space()='Add New']")));
        }

        @AfterEach
        public void tearDown() {
                if (driver != null) {
                        driver.quit();
                }
        }

        /**
         * Genera un sufijo único corto para evitar colisiones entre ejecuciones
         * simultáneas (respeta maxLength=40).
         */
        private String generarSufijoUnico() {
                return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        }

        /**
         * Desplaza el elemento al centro y hace clic reintentando si Socket.io
         * re-renderiza la tabla.
         */
        private void clickSeguro(By locator) {
                wait.until(d -> {
                        try {
                                WebElement elemento = d.findElement(locator);
                                if (!elemento.isDisplayed() || !elemento.isEnabled()) {
                                        return false;
                                }
                                ((JavascriptExecutor) d).executeScript(
                                                "arguments[0].scrollIntoView({block: 'center'});", elemento);
                                elemento.click();
                                return true;
                        } catch (StaleElementReferenceException | ElementClickInterceptedException
                                        | NoSuchElementException e) {
                                return false;
                        }
                });
        }

        /**
         * Lee el texto de una celda específica buscando por correo único (resistente a
         * re-renderizados).
         */
        private String leerTextoCeldaPorCorreo(String email, int indiceColumna) {
                By locator = By.xpath("//table//tbody//tr[td[2][normalize-space()='" + email + "']]/td[" + indiceColumna
                                + "]");
                return wait.until(d -> {
                        try {
                                WebElement celda = d.findElement(locator);
                                return celda.getText();
                        } catch (StaleElementReferenceException | NoSuchElementException e) {
                                return null;
                        }
                });
        }

        /**
         * Cuenta cuántas filas en la tabla contienen exactamente el correo indicado
         * (inmune a filas de otros usuarios).
         */
        private long contarFilasConCorreo(String email) {
                By locator = By.xpath("//table//tbody//tr/td[2][normalize-space()='" + email + "']");
                for (int intento = 0; intento < 3; intento++) {
                        try {
                                List<WebElement> celdasCorreo = driver.findElements(locator);
                                return celdasCorreo.size();
                        } catch (StaleElementReferenceException e) {
                                // Reintentar si otro usuario actualizó la tabla en tiempo real durante la
                                // consulta
                        }
                }
                return driver.findElements(locator).size();
        }

        /** Abre el modal "Add User" haciendo clic en el botón "Add New". */
        private void abrirModalAgregarUsuario() {
                clickSeguro(By.xpath("//button[normalize-space()='Add New']"));
                wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".ui.modal form")));
        }

        /**
         * Abre el modal "Edit User" de la fila correspondiente al correo único
         * indicado.
         */
        private void abrirModalEditarUsuarioPorCorreo(String email) {
                clickSeguro(By.xpath("//table//tbody//tr[td[2][normalize-space()='" + email
                                + "']]//button[normalize-space()='Edit']"));
                wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".ui.modal form")));
                // Esperar a que componentWillMount cargue los datos actuales del usuario en el
                // formulario
                wait.until(ExpectedConditions.attributeToBe(By.name("email"), "value", email));
        }

        /** Limpia un input controlado por React y escribe el nuevo valor. */
        private void limpiarYEscribir(WebElement input, String valor) {
                Keys modificador = System.getProperty("os.name").toLowerCase().contains("mac")
                                ? Keys.COMMAND
                                : Keys.CONTROL;
                input.click();
                input.sendKeys(Keys.chord(modificador, "a"), Keys.BACK_SPACE);
                input.sendKeys(valor);
        }

        /**
         * Llena los campos del formulario (Add o Edit) y hace clic en el botón de
         * envío.
         */
        private void llenarYEnviarFormulario(String nombre, String email, String edad, String genero,
                        String textoBotonEnviar) {
                WebElement inputNombre = wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("name")));
                if (nombre != null) {
                        limpiarYEscribir(inputNombre, nombre);
                }

                if (email != null) {
                        WebElement inputEmail = driver.findElement(By.name("email"));
                        limpiarYEscribir(inputEmail, email);
                }

                if (edad != null) {
                        WebElement inputEdad = driver.findElement(By.name("age"));
                        limpiarYEscribir(inputEdad, edad);
                }

                // Seleccionar opción en el dropdown de Semantic UI ("Male", "Female" o "Do Not
                // Disclose") si se indicó
                if (genero != null && !genero.isEmpty()) {
                        clickSeguro(By.cssSelector(".ui.modal div[role='listbox']"));
                        clickSeguro(By.xpath(
                                        "//div[contains(@class,'modal')]//div[@role='option'][normalize-space()='"
                                                        + genero + "']"));
                }

                clickSeguro(By.xpath("//div[contains(@class,'modal')]//button[normalize-space()='" + textoBotonEnviar
                                + "']"));
        }

        /** Cierra el modal activo mediante el ícono de cierre. */
        private void cerrarModal() {
                clickSeguro(By.cssSelector(".ui.modal i.close.icon"));
                wait.until(ExpectedConditions.invisibilityOfElementLocated(By.cssSelector(".ui.modal")));
        }

        /**
         * Crea un usuario propio previo vía UI para preparar precondiciones aisladas de
         * otros usuarios.
         */
        private void crearUsuarioAuxiliar(String nombre, String email, String edad, String genero) {
                abrirModalAgregarUsuario();
                llenarYEnviarFormulario(nombre, email, edad, genero, "Add");
                wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.success .ui.success.message")));
                cerrarModal();
                wait.until(ExpectedConditions.presenceOfElementLocated(
                                By.xpath("//table//tbody//tr/td[2][normalize-space()='" + email + "']")));
        }

        @Test
        public void testCrearUsuarioCaminoFeliz() {
                // Arrange: Datos únicos para evitar colisiones con pruebas simultáneas
                String sufijo = generarSufijoUnico();
                String nombre = "Sel_" + sufijo;
                String email = "sel_" + sufijo + "@correo.com";
                String edad = "25";
                String genero = "Male";

                // Act: Abrir modal, llenar datos y guardar
                abrirModalAgregarUsuario();
                llenarYEnviarFormulario(nombre, email, edad, genero, "Add");

                // Assert:
                // 1. Verificar el mensaje de éxito dentro del modal
                WebElement mensajeExito = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.success .ui.success.message")));
                assertThat(mensajeExito.isDisplayed()).isTrue();
                assertThat(mensajeExito.getText()).contains("Nice one!");
                assertThat(mensajeExito.getText()).contains("Successfully added!");

                // 2. Cerrar el modal y verificar únicamente la fila de nuestro correo en la
                // tabla
                cerrarModal();
                assertThat(leerTextoCeldaPorCorreo(email, 1)).isEqualTo(nombre);
                assertThat(contarFilasConCorreo(email)).isEqualTo(1);
        }

        @Test
        public void testCrearUsuarioCorreoRepetido() {
                // Arrange: Creamos primero un usuario propio para garantizar que ese correo ya
                // existe
                String sufijo = generarSufijoUnico();
                String emailRepetido = "rep_" + sufijo + "@correo.com";
                crearUsuarioAuxiliar("Orig_" + sufijo, emailRepetido, "28", "Male");

                // Act: Intentar crear otro usuario usando exactamente el mismo correo
                abrirModalAgregarUsuario();
                String nombreDuplicado = "Dup_" + sufijo;
                llenarYEnviarFormulario(nombreDuplicado, emailRepetido, "30", "Female", "Add");

                // Assert:
                // 1. Verificar el mensaje de advertencia/error por correo duplicado
                WebElement mensajeError = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.warning .ui.warning.message")));
                assertThat(mensajeError.isDisplayed()).isTrue();
                assertThat(mensajeError.getText()).contains("Woah!");
                assertThat(mensajeError.getText()).contains("That email is already taken.");

                // 2. Cerrar modal y confirmar que nuestro correo no se duplicó ni cambió de
                // nombre
                cerrarModal();
                assertThat(contarFilasConCorreo(emailRepetido)).isEqualTo(1);
                assertThat(leerTextoCeldaPorCorreo(emailRepetido, 1)).isEqualTo("Orig_" + sufijo);
        }

        @Test
        public void testCrearUsuarioDatoIncompleto() {
                // Arrange: Datos únicos dejando el campo Gender sin seleccionar para activar la
                // validación del formulario
                String sufijo = generarSufijoUnico();
                String nombre = "Inc_" + sufijo;
                String email = "inc_" + sufijo + "@correo.com";

                // Act: Abrir modal, llenar Name, Email y Age omitiendo Gender, y hacer clic en
                // Add
                abrirModalAgregarUsuario();
                llenarYEnviarFormulario(nombre, email, "25", null, "Add");

                // Assert:
                // 1. Verificar el mensaje de advertencia en el modal indicando que faltan
                // campos obligatorios
                WebElement mensajeError = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.warning .ui.warning.message")));
                assertThat(mensajeError.isDisplayed()).isTrue();
                assertThat(mensajeError.getText()).contains("Woah!");
                assertThat(mensajeError.getText())
                                .contains("Please fill out all fields: Name, Email, Age, and Gender.");

                // 2. Cerrar modal y verificar que el usuario incompleto NO se agregó a la tabla
                cerrarModal();
                assertThat(contarFilasConCorreo(email)).isEqualTo(0);
        }

        @Test
        public void testEditarUsuarioCaminoFeliz() {
                // Arrange: Crear un usuario propio para editarlo sin depender de registros
                // ajenos
                String sufijo = generarSufijoUnico();
                String emailOriginal = "ed1_" + sufijo + "@correo.com";
                crearUsuarioAuxiliar("Orig_" + sufijo, emailOriginal, "24", "Male");

                String nombreEditado = "Edit_" + sufijo;
                String emailEditado = "ed2_" + sufijo + "@correo.com";
                String edadEditada = "31";
                String generoEditado = "Female";

                // Act: Abrir modal de edición del usuario por su correo y guardar nuevos
                // valores
                abrirModalEditarUsuarioPorCorreo(emailOriginal);
                llenarYEnviarFormulario(nombreEditado, emailEditado, edadEditada, generoEditado, "Save");

                // Assert:
                // 1. Verificar mensaje de éxito en el modal de edición
                WebElement mensajeExito = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.success .ui.success.message")));
                assertThat(mensajeExito.isDisplayed()).isTrue();
                assertThat(mensajeExito.getText()).contains("Nice one!");
                assertThat(mensajeExito.getText()).contains("Successfully updated!");

                // 2. Cerrar modal y comprobar los cambios directamente en la fila de nuestro
                // nuevo correo
                cerrarModal();
                assertThat(leerTextoCeldaPorCorreo(emailEditado, 1)).isEqualTo(nombreEditado);
                assertThat(leerTextoCeldaPorCorreo(emailEditado, 2)).isEqualTo(emailEditado);
                assertThat(leerTextoCeldaPorCorreo(emailEditado, 3)).isEqualTo(edadEditada);
                assertThat(leerTextoCeldaPorCorreo(emailEditado, 4)).isEqualTo("f");
                assertThat(contarFilasConCorreo(emailOriginal)).isEqualTo(0);
                assertThat(contarFilasConCorreo(emailEditado)).isEqualTo(1);
        }

        @Test
        public void testEditarUsuarioCorreoRepetido() {
                // Arrange: Crear dos usuarios propios; intentaremos editar el segundo con el
                // correo del primero
                String sufijo = generarSufijoUnico();
                String emailExistente = "u1_" + sufijo + "@correo.com";
                String nombreSegundo = "U2_" + sufijo;
                String emailSegundo = "u2_" + sufijo + "@correo.com";

                crearUsuarioAuxiliar("U1_" + sufijo, emailExistente, "26", "Male");
                crearUsuarioAuxiliar(nombreSegundo, emailSegundo, "29", "Female");

                // Act: Abrir edición del segundo usuario e intentar asignarle el correo del
                // primero
                abrirModalEditarUsuarioPorCorreo(emailSegundo);
                llenarYEnviarFormulario("Dup_" + sufijo, emailExistente, "35", "Female", "Save");

                // Assert:
                // 1. Verificar mensaje de advertencia por correo repetido
                WebElement mensajeError = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.warning .ui.warning.message")));
                assertThat(mensajeError.isDisplayed()).isTrue();
                assertThat(mensajeError.getText()).contains("Woah!");
                assertThat(mensajeError.getText()).contains("That email is already taken.");

                // 2. Cerrar modal y validar que ambos registros conservaron sus correos y datos
                // originales
                cerrarModal();
                assertThat(contarFilasConCorreo(emailExistente)).isEqualTo(1);
                assertThat(contarFilasConCorreo(emailSegundo)).isEqualTo(1);
                assertThat(leerTextoCeldaPorCorreo(emailSegundo, 1)).isEqualTo(nombreSegundo);
        }

        @Test
        public void testEditarUsuarioCorreoFormatoInvalido() {
                // Arrange: Crear un usuario propio para intentar actualizarlo con un correo de
                // formato inválido
                String sufijo = generarSufijoUnico();
                String nombreOriginal = "Orig_" + sufijo;
                String emailOriginal = "fmt_" + sufijo + "@correo.com";
                crearUsuarioAuxiliar(nombreOriginal, emailOriginal, "25", "Male");

                // Correo con '@' pero sin dominio válido (supera type="email" de HTML5 y
                // dispara la validación del backend)
                String emailInvalido = "invalido_" + sufijo + "@sinpunto";

                // Act: Abrir modal de edición, ingresar el correo inválido y hacer clic en Save
                abrirModalEditarUsuarioPorCorreo(emailOriginal);
                llenarYEnviarFormulario("Nuevo_" + sufijo, emailInvalido, "30", "Female", "Save");

                // Assert:
                // 1. Verificar el mensaje de advertencia por formato de correo inválido
                WebElement mensajeError = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector("form.ui.form.warning .ui.warning.message")));
                assertThat(mensajeError.isDisplayed()).isTrue();
                assertThat(mensajeError.getText()).contains("Woah!");
                assertThat(mensajeError.getText()).contains("Email must be valid.");

                // 2. Cerrar modal y comprobar que el usuario conservó sus datos originales sin
                // guardar el correo inválido
                cerrarModal();
                assertThat(contarFilasConCorreo(emailInvalido)).isEqualTo(0);
                assertThat(contarFilasConCorreo(emailOriginal)).isEqualTo(1);
                assertThat(leerTextoCeldaPorCorreo(emailOriginal, 1)).isEqualTo(nombreOriginal);
        }

        @Test
        public void testEliminarUsuarioCaminoFeliz() {
                // Arrange: Crear un usuario propio para eliminarlo sin afectar registros de
                // otros usuarios
                String sufijo = generarSufijoUnico();
                String nombre = "Del_" + sufijo;
                String email = "del_" + sufijo + "@correo.com";
                crearUsuarioAuxiliar(nombre, email, "27", "Male");
                assertThat(contarFilasConCorreo(email)).isEqualTo(1);

                // Act: Hacer clic en "Delete" de la fila de nuestro usuario y confirmar con
                // "Yes"
                clickSeguro(By.xpath("//table//tbody//tr[td[2][normalize-space()='" + email
                                + "']]//button[normalize-space()='Delete']"));

                WebElement mensajeConfirmacion = wait.until(ExpectedConditions.visibilityOfElementLocated(
                                By.cssSelector(".ui.modal .content p")));
                assertThat(mensajeConfirmacion.getText()).contains("Are you sure you want to delete " + nombre + "?");

                clickSeguro(By.xpath("//div[contains(@class,'modal')]//button[normalize-space()='Yes']"));

                // Assert:
                // 1. El modal de confirmación debe cerrarse automáticamente tras eliminar
                wait.until(ExpectedConditions.invisibilityOfElementLocated(By.cssSelector(".ui.modal")));

                // 2. El usuario eliminado ya no debe existir en la tabla
                By filaCorreo = By.xpath("//table//tbody//tr/td[2][normalize-space()='" + email + "']");
                wait.until(ExpectedConditions.numberOfElementsToBe(filaCorreo, 0));
                assertThat(contarFilasConCorreo(email)).isEqualTo(0);
        }

        @Test
        public void testBuscarUsuarioCaminoFeliz() {
                // Arrange: Crear un usuario propio con datos únicos para localizarlo después en
                // la tabla
                String sufijo = generarSufijoUnico();
                String nombre = "Bus_" + sufijo;
                String email = "bus_" + sufijo + "@correo.com";
                String edad = "33";
                crearUsuarioAuxiliar(nombre, email, edad, "Female");

                // Act: Buscar en la tabla la fila cuyo correo coincide exactamente con el del
                // usuario creado
                By filaUsuario = By.xpath("//table//tbody//tr[td[2][normalize-space()='" + email + "']]");
                WebElement fila = wait.until(ExpectedConditions.visibilityOfElementLocated(filaUsuario));

                // Assert:
                // 1. El usuario se encuentra una sola vez y su fila es visible
                assertThat(fila.isDisplayed()).isTrue();
                assertThat(contarFilasConCorreo(email)).isEqualTo(1);

                // 2. Los datos de la fila encontrada corresponden al usuario buscado
                assertThat(leerTextoCeldaPorCorreo(email, 1)).isEqualTo(nombre);
                assertThat(leerTextoCeldaPorCorreo(email, 2)).isEqualTo(email);
                assertThat(leerTextoCeldaPorCorreo(email, 3)).isEqualTo(edad);
                assertThat(leerTextoCeldaPorCorreo(email, 4)).isEqualTo("f");

                // 3. Un correo que nunca se registró no aparece en la tabla
                assertThat(contarFilasConCorreo("inexistente_" + sufijo + "@correo.com")).isEqualTo(0);
        }
}