// Constante que contiene la lista completa de monedas Fiat (ISO 4217), ordenada alfabéticamente por código, faltan alguans pero meee.

// Espera a que todo el contenido del HTML esté cargado antes de ejecutar el script.
document.addEventListener('DOMContentLoaded', () => {

    // ****************************************************************
    // Manejo de limite superio para el offset
    // ****************************************************************

    // Seleccionar los elementos de entrada por su ID.
    const limitInput = document.getElementById('limit-input');
    const offsetInput = document.getElementById('offset-input');

    //Función para actualizar el atributo 'max' del offset y validar su valor actual.
    function updateOffsetMax() {
        // 4. Obtener el valor de 'Resultados' y convertirlo a un número entero.
        const limitValue = parseInt(limitInput.value, 10);

        // Calcular el nuevo máximo para el offset.
        // Se usa Math.max para asegurar que el máximo nunca sea menor que 0.
        const newMax = Math.max(0, limitValue - 1);

        // Establecer el nuevo atributo 'max' en el campo de offset.
        offsetInput.max = newMax;

        // 5. Validar el valor actual del offset.
        // Si el valor actual del offset es mayor que el nuevo máximo permitido...
        if (parseInt(offsetInput.value, 10) > newMax) {
            // ...ajustar el valor del offset a ese nuevo máximo.
            offsetInput.value = newMax;
        }
    }

    // 2. Añadir un 'event listener' al campo 'Resultados'.
    // El evento 'input' se dispara cada vez que el valor cambia.
    limitInput.addEventListener('input', updateOffsetMax);

    // Llamada inicial al cargar la página.
    // Esto asegura que el 'max' del offset se configure correctamente 
    // con los valores por defecto del HTML al iniciar la aplicación.
    updateOffsetMax();

    // ****************************************************************
    // Manejo de opciones de monedas fiat
    // ****************************************************************

    const fiatSelect = document.getElementById('divisas');

    // Limpiamos las opciones estáticas del HTML.
    fiatSelect.innerHTML = '';

    // Usamos la constante MONEDAS_FIAT definida en este mismo archivo.
    MONEDAS_FIAT.forEach(moneda => {
        const option = document.createElement('option');
        option.value = moneda.codigo;
        option.textContent = `(${moneda.codigo}) ${moneda.divisa} `;
        fiatSelect.appendChild(option);
    });

    // Establecemos el Peso Mexicano (MXN) como valor por defecto, relevante para su ubicación.
    fiatSelect.value = 'MXN';

});