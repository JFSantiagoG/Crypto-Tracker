document.addEventListener('DOMContentLoaded', () => {
    const API_ENDPOINT = 'http://34.31.219.176:8080/api/prices/latest';
    const pricesContainer = document.getElementById('latest-prices-container');
    const singleCoinSelect = document.getElementById('single-coin-select');
    const regressionCoinSelect = document.getElementById('regression-coin-select');
    const regressionGraphContainer = document.getElementById('regression-graph-container');

    // Función para mostrar alertas con Bootstrap Modal
    function mostrarAlerta(mensaje, tipo = 'warning') {
        const modal = new bootstrap.Modal(document.getElementById('alertModal'));
        const title = document.getElementById('alertModalLabel');
        const body = document.getElementById('alertModalBody');

        // Iconos y configuraciones según el tipo
        const configuraciones = {
            warning: {
                icono: 'bi-exclamation-triangle-fill text-warning',
                titulo: 'Atención',
                btnClass: 'btn-warning'
            },
            error: {
                icono: 'bi-x-circle-fill text-danger',
                titulo: 'Error',
                btnClass: 'btn-danger'
            },
            success: {
                icono: 'bi-check-circle-fill text-success',
                titulo: 'Éxito',
                btnClass: 'btn-success'
            },
            info: {
                icono: 'bi-info-circle-fill text-info',
                titulo: 'Información',
                btnClass: 'btn-info'
            }
        };

        const config = configuraciones[tipo];
        title.innerHTML = `<i class="${config.icono} me-2"></i>${config.titulo}`;
        body.textContent = mensaje;

        // Cambiar el color del botón según el tipo
        const btnOk = document.getElementById('alertModalBtn');
        btnOk.className = `btn ${config.btnClass}`;

        modal.show();
    }

    // Mapeo de iconos de criptomonedas
    const cryptoIcons = {
        'BTC': '../imagenes/bitcoin.png',
        'ETH': '../imagenes/ethereum.png',
        'XRP': '../imagenes/xrp.png',
        'SOL': '../imagenes/solana.png',
        'TRX': '../imagenes/tron.png',
        'DOGE': '../imagenes/dogecoin.png',
        'ADA': '../imagenes/cardano.png',
        '______HYPE': '../imagenes/hyperliquid.png',
        "\"Hyperliquid-______HYPE\"": '../imagenes/hyperliquid.png',
        'BCH': '../imagenes/bitcoin-cash.png',
        'LINK': '../imagenes/chainlink.png'
    };

    function getCryptoIcon(coinCode) {
        return cryptoIcons[coinCode] || `https://placehold.co/40x40/333/fff?text=${coinCode}`;
    }

    const mockData = [
        { code: 'BTC', name: 'Bitcoin', price: 67890.50, rate: 0.025 },
        { code: 'ETH', name: 'Ethereum', price: 3456.78, rate: -0.015 },
        { code: 'XRP', name: 'XRP', price: 0.52, rate: 0.045 },
        { code: 'SOL', name: 'Solana', price: 198.34, rate: 0.032 },
        { code: 'TRX', name: 'TRON', price: 0.089, rate: 0.018 },
        { code: 'DOGE', name: 'Dogecoin', price: 0.142, rate: 0.067 },
        { code: 'ADA', name: 'Cardano', price: 0.456, rate: -0.008 },
        { code: '______HYPE', name: 'Hyperliquid', price: 28.45, rate: 0.156 },
        { code: 'BCH', name: 'Bitcoin Cash', price: 445.67, rate: -0.023 },
        { code: 'LINK', name: 'Chainlink', price: 23.78, rate: 0.041 }
    ];

    // Función para crear diferentes tipos de indicadores de carga
    function crearIndicadorCarga(tipo = 'default', mensaje = 'Cargando...', altura = '200px') {
        const tipos = {
            default: `
                <div class="loading-container" style="min-height: ${altura};">
                    <div class="loader"></div>
                    <div class="loading-text animated">${mensaje}</div>
                </div>
            `,
            large: `
                <div class="loading-container" style="min-height: ${altura};">
                    <div class="loader-large"></div>
                    <div class="loading-text animated">${mensaje}</div>
                </div>
            `,
            dots: `
                <div class="loading-container" style="min-height: ${altura};">
                    <div class="loader-dots">
                        <span></span>
                        <span></span>
                        <span></span>
                    </div>
                    <div class="loading-text animated">${mensaje}</div>
                </div>
            `,
            pulse: `
                <div class="loading-container" style="min-height: ${altura};">
                    <div class="loader-pulse"></div>
                    <div class="loading-text animated">${mensaje}</div>
                </div>
            `,
            graph: `
                <div class="graph-loading">
                    <div class="loader-large"></div>
                    <div class="loading-text animated">${mensaje}</div>
                    <small class="text-muted mt-2">Generando visualización...</small>
                </div>
            `,
            bootstrap: `
                <div class="d-flex justify-content-center align-items-center" style="min-height: ${altura};">
                    <div class="spinner-border text-primary" role="status">
                        <span class="visually-hidden">${mensaje}</span>
                    </div>
                    <div class="ms-3 loading-text">${mensaje}</div>
                </div>
            `,
            empty: `
                <div class="empty-state-container" style="min-height: ${altura};">
                    <div class="empty-state-icon">
                        <i class="bi bi-inbox text-muted" style="font-size: 3rem;"></i>
                    </div>
                    <div class="empty-state-text">
                        <h5 class="text-muted">${mensaje}</h5>
                        <p class="text-muted small">No hay datos disponibles en este momento</p>
                    </div>
                </div>
            `,
            error: `
                <div class="error-state-container" style="min-height: ${altura};">
                    <div class="error-state-icon">
                        <i class="bi bi-exclamation-triangle text-warning" style="font-size: 3rem;"></i>
                    </div>
                    <div class="error-state-text">
                        <h5 class="text-warning">${mensaje}</h5>
                        <p class="text-muted small">Intenta recargar la página o contacta al soporte</p>
                    </div>
                </div>
            `
        };

        return tipos[tipo] || tipos.default;
    }

    // Función para crear skeleton loading para la lista de criptomonedas
    function crearSkeletonCrypto(cantidad = 5) {
        let html = '';
        for (let i = 0; i < cantidad; i++) {
            html += `
                <div class="skeleton-item">
                    <div class="skeleton-crypto">
                        <div class="skeleton-icon"></div>
                        <div class="skeleton-text">
                            <div class="skeleton-line medium"></div>
                            <div class="skeleton-line short"></div>
                        </div>
                        <div class="skeleton-price">
                            <div class="skeleton-line short"></div>
                            <div class="skeleton-line medium"></div>
                        </div>
                    </div>
                </div>
            `;
        }
        return html;
    }

    async function fetchAndRenderPrices() {
        // Mostrar skeleton loading más realista
        pricesContainer.innerHTML = `
            <div class="placeholder-container">
                <div class="d-flex align-items-center mb-3">
                    <div class="spinner-border spinner-border-sm text-primary me-2" role="status"></div>
                    <span class="text-muted">Obteniendo últimos precios de criptomonedas...</span>
                </div>
                ${crearSkeletonCrypto(8)}
            </div>
        `;

        try {
            const res = await fetch(API_ENDPOINT);
            const data = res.ok ? await res.json() : mockData;

            // Simular un pequeño delay para mostrar la animación
            setTimeout(() => {
                renderPrices(data);
                populateCheckboxes(data);
                populateRegressionSelect(data);
                mostrarGraficoInicial();
            }, 800);
        } catch {
            setTimeout(() => {
                renderPrices(mockData);
                populateCheckboxes(mockData);
                populateRegressionSelect(mockData);
                mostrarGraficoInicial();
            }, 800);
        }
    }

    function renderPrices(data) {
        if (!data || data.length === 0) {
            pricesContainer.innerHTML = crearIndicadorCarga(
                'empty',
                'No se encontraron criptomonedas',
                '200px'
            );
            return;
        }

        pricesContainer.innerHTML = '';

        data.forEach((coin, index) => {
            const item = document.createElement('div');
            item.className = 'list-group-item d-flex justify-content-between align-items-center fade-in';
            item.style.animationDelay = `${index * 0.1}s`; // Escalonar las animaciones

            const colorClass = parseFloat(coin.rate) >= 0 ? 'price-up' : 'price-down';
            const selectedCurrency = document.getElementById('divisa')?.value || 'USD';
            const price = coin.price.toLocaleString('en-US', {
                style: 'currency',
                currency: selectedCurrency,
                minimumFractionDigits: 2,
                maximumFractionDigits: 8
            });

            item.innerHTML = `
                <div class="d-flex align-items-center">
                    <img src="${getCryptoIcon(coin.code)}" alt="${coin.code}" class="crypto-icon" onerror="this.src='https://placehold.co/40x40/333/fff?text=${coin.code}'">
                    <div>
                        <strong>${coin.name}</strong> <br>
                        <small class="text-muted">${coin.code}</small>
                    </div>
                </div>
                <div class="text-end">
                    <div>${price}</div>
                    <div class="${colorClass}">${(coin.rate * 100).toFixed(2)}%</div>
                </div>
            `;
            pricesContainer.appendChild(item);
        });
    }

    function populateCheckboxes(data) {
        const container = document.getElementById('regression-coin-checkboxes');
        if (!container) return;

        container.innerHTML = '';

        if (!data || data.length === 0) {
            container.innerHTML = `
                <div class="col-12 text-center text-muted p-3">
                    <i class="bi bi-info-circle me-2"></i>
                    No hay criptomonedas disponibles para seleccionar
                </div>
            `;
            return;
        }

        data.forEach(c => {
            const div = document.createElement('div');
            div.className = 'col-6 form-check';

            div.innerHTML = `
                <input class="form-check-input" type="checkbox" value="${c.code}" id="chk-${c.code}">
                <label class="form-check-label" for="chk-${c.code}">
                    <img src="${getCryptoIcon(c.code)}" alt="${c.code}" class="crypto-icon-small me-1" style="width: 16px; height: 16px;">
                    ${c.name} (${c.code})
                </label>
            `;
            container.appendChild(div);
        });
    }

    function populateRegressionSelect(data) {
        const select = regressionCoinSelect;
        if (!select) return;

        select.innerHTML = '';

        // Agregar opción placeholder al inicio
        const placeholderOption = document.createElement('option');
        placeholderOption.value = '';
        placeholderOption.textContent = 'Seleccionar criptomoneda para análisis';
        placeholderOption.disabled = true;
        placeholderOption.selected = true;
        select.appendChild(placeholderOption);

        if (!data || data.length === 0) {
            const noDataOption = document.createElement('option');
            noDataOption.value = '';
            noDataOption.textContent = 'No hay datos disponibles';
            noDataOption.disabled = true;
            select.appendChild(noDataOption);
            select.disabled = true;
            return;
        }

        data.forEach(c => {
            const option = document.createElement('option');
            option.value = c.code;
            option.textContent = `${c.name} (${c.code})`;
            select.appendChild(option);
        });

        select.disabled = false;
    }

    // Función para convertir tiempo HH:MM a solo hora (0-23)
    function parseTimeToHour(timeString) {
        if (!timeString) return null;
        const [hours] = timeString.split(':');
        return parseInt(hours, 10);
    }

    // Función para calcular la diferencia de horas entre dos tiempos
    function calcularDiferenciaHoras(startTime, endTime) {
        const start = parseTimeToHour(startTime);
        const end = parseTimeToHour(endTime);

        if (start === null || end === null) return 0;

        let diff;
        if (end >= start) {
            diff = end - start;
        } else {
            // Cruce de medianoche: ej. 19:00 a 06:00 = 11 horas
            diff = (24 - start) + end;
        }

        return diff;
    }

    // Función para crear contenedor de hover
    function crearContenedorHover(imgSrc, altText) {
        const container = document.createElement('div');
        container.className = 'graph-hover-container';

        const img = document.createElement('img');
        img.src = imgSrc;
        img.alt = altText;
        img.className = 'graph-image img-fluid';

        const overlay = document.createElement('div');
        overlay.className = 'graph-overlay';

        const overlayContent = document.createElement('div');
        overlayContent.className = 'overlay-text';
        overlayContent.innerHTML = `
            <i class="bi bi-zoom-in overlay-icon d-block"></i>
            Click para ampliar
        `;

        overlay.appendChild(overlayContent);
        container.appendChild(img);
        container.appendChild(overlay);

        // Agregar evento click para abrir modal
        container.addEventListener('click', function () {
            const modal = new bootstrap.Modal(document.getElementById('graphModal'));
            const modalTitle = document.getElementById('graphModalLabel');
            const modalImage = document.getElementById('modalImage');

            if (modalImage && modalTitle) {
                modalImage.src = img.src;
                modalImage.alt = img.alt;
                modalTitle.innerHTML = `<i class="bi bi-graph-up me-2"></i>${img.alt}`;
                modal.show();
            }
        });

        return container;
    }

    // Mostrar la imagen de regresión según la moneda seleccionada y horarios
    function mostrarGraficoRegresion(coin, startTime = null, endTime = null) {
        if (!regressionGraphContainer) return;

        regressionGraphContainer.innerHTML = '';
        if (!coin) {
            regressionGraphContainer.innerHTML = crearIndicadorCarga(
                'empty',
                'Selecciona una criptomoneda',
                '300px'
            );
            return;
        }

        // Cambia esta URL si tu servidor corre en otra dirección o puerto
        const backendURL = 'http://34.9.7.243:8081';

        let url = `${backendURL}/graficas/regresion?coin=${encodeURIComponent(coin)}`;

        // Agregar parámetros de tiempo si se proporcionan
        if (startTime !== null) {
            url += `&start=${startTime}`;
        }
        if (endTime !== null) {
            url += `&end=${endTime}`;
        }

        console.log('Generando gráfico con URL:', url);

        // Mostrar indicador de carga personalizado para gráficos
        regressionGraphContainer.innerHTML = `
            <div class="graph-loading-container">
                <div class="d-flex align-items-center justify-content-center mb-3" style="min-height: 100px;">
                    <div class="spinner-border text-primary me-3" role="status"></div>
                    <div>
                        <div class="fw-bold">Generando análisis de regresión</div>
                        <small class="text-muted">${coin} • Procesando datos históricos...</small>
                    </div>
                </div>
                <div class="progress" style="height: 6px;">
                    <div class="progress-bar progress-bar-striped progress-bar-animated" 
                         role="progressbar" style="width: 100%"></div>
                </div>
            </div>
        `;

        // Crear imagen temporal para verificar carga
        const tempImg = new Image();

        tempImg.onload = function () {
            // Simular un pequeño delay para mostrar la transición
            setTimeout(() => {
                regressionGraphContainer.innerHTML = '';
                const container = crearContenedorHover(url, `Gráfico de regresión para ${coin}`);
                container.classList.add('fade-in'); // Añadir animación de entrada
                regressionGraphContainer.appendChild(container);
            }, 500);
        };

        tempImg.onerror = function () {
            regressionGraphContainer.innerHTML = `
                <div class="alert alert-warning d-flex align-items-center" role="alert">
                    <i class="bi bi-exclamation-triangle-fill me-2"></i>
                    <div>
                        <strong>Error al cargar gráfico:</strong><br>
                        <small>No se pudo generar el gráfico para ${coin}. 
                        Verifica que el servidor esté ejecutándose en el puerto 8081 o intenta con otra criptomoneda.</small>
                    </div>
                </div>
            `;
        };

        // Forzar la carga de la imagen
        tempImg.src = url;
    }

    // Funcionalidad para gráfico de comparación/superposición
    const btnGenSingleGraph = document.getElementById('btn-gen-single-graph');
    const singleGraphContainer = document.getElementById('single-graph-container');

    if (btnGenSingleGraph) {
        btnGenSingleGraph.addEventListener('click', () => {
            const checkboxes = document.querySelectorAll('#regression-coin-checkboxes input[type="checkbox"]:checked');
            const hoursInput = document.getElementById('single-coin-hours');

            if (checkboxes.length === 0) {
                mostrarAlerta('Por favor selecciona al menos una criptomoneda para comparar', 'warning');
                return;
            }

            const selectedCoins = Array.from(checkboxes).map(cb => cb.value);
            const hours = parseInt(hoursInput?.value) || 24;

            if (hours < 1 || hours > 24) {
                mostrarAlerta('Las horas deben estar entre 1 y 24', 'warning');
                return;
            }

            mostrarGraficoComparacion(selectedCoins, hours);
        });
    }

    // Función para mostrar gráfico de comparación
    function mostrarGraficoComparacion(coins, hours) {
        if (!singleGraphContainer) return;

        singleGraphContainer.innerHTML = '';
        if (!coins || coins.length === 0) {
            singleGraphContainer.innerHTML = crearIndicadorCarga(
                'empty',
                'Selecciona criptomonedas para comparar',
                '300px'
            );
            return;
        }

        const backendURL = 'http://34.9.7.243:8081';
        const coinsParam = coins.join(',');
        const url = `${backendURL}/graficas/comparacion?coins=${encodeURIComponent(coinsParam)}&hours=${hours}`;

        console.log('Generando gráfico de comparación con URL:', url);

        // Mostrar indicador de carga con información específica
        singleGraphContainer.innerHTML = `
            <div class="comparison-loading-container">
                <div class="d-flex align-items-center justify-content-center mb-3" style="min-height: 120px;">
                    <div class="spinner-border text-success me-3" role="status"></div>
                    <div>
                        <div class="fw-bold">Generando comparación de precios</div>
                        <small class="text-muted">${coins.join(', ')} • Últimas ${hours} horas</small>
                        <div class="mt-1">
                            <span class="badge bg-primary me-1">${coins.length} moneda${coins.length > 1 ? 's' : ''}</span>
                            <span class="badge bg-info">${hours}h período</span>
                        </div>
                    </div>
                </div>
                <div class="progress" style="height: 6px;">
                    <div class="progress-bar bg-success progress-bar-striped progress-bar-animated" 
                         role="progressbar" style="width: 100%"></div>
                </div>
            </div>
        `;

        // Crear imagen temporal para verificar carga
        const tempImg = new Image();

        tempImg.onload = function () {
            setTimeout(() => {
                singleGraphContainer.innerHTML = '';
                const container = crearContenedorHover(url, `Gráfico de comparación: ${coins.join(', ')} - Últimas ${hours} horas`);
                container.classList.add('fade-in');
                singleGraphContainer.appendChild(container);
            }, 600);
        };

        tempImg.onerror = function () {
            singleGraphContainer.innerHTML = `
                <div class="alert alert-warning d-flex align-items-center" role="alert">
                    <i class="bi bi-exclamation-triangle-fill me-2"></i>
                    <div>
                        <strong>Error al cargar comparación:</strong><br>
                        <small>No se pudo generar el gráfico de comparación. 
                        Verifica que el servidor esté ejecutándose en el puerto 8081.</small>
                    </div>
                </div>
            `;
        };

        // Forzar la carga de la imagen
        tempImg.src = url;
    }

    // Evento CORREGIDO para actualizar gráfico cuando cambia selección
    const btnGenRegression = document.getElementById('btn-gen-regression');
    if (btnGenRegression) {
        btnGenRegression.addEventListener('click', () => {
            const selectedCoin = regressionCoinSelect?.value;
            const startTimeInput = document.getElementById('regression-start-time')?.value;
            const endTimeInput = document.getElementById('regression-end-time')?.value;

            if (!selectedCoin) {
                mostrarAlerta('Por favor selecciona una criptomoneda para el análisis', 'warning');
                return;
            }

            if (!startTimeInput || !endTimeInput) {
                mostrarAlerta('Por favor selecciona tanto la hora de inicio como la de fin', 'warning');
                return;
            }

            // Validar que el rango no exceda 23 horas
            const horasDiferencia = calcularDiferenciaHoras(startTimeInput, endTimeInput);

            if (horasDiferencia > 23) {
                mostrarAlerta(`El rango seleccionado es de ${horasDiferencia} horas. El máximo permitido es 23 horas.`, 'error');
                return;
            }

            if (horasDiferencia === 0) {
                mostrarAlerta('La hora de inicio y fin no pueden ser iguales. Selecciona un rango de al menos 1 hora.', 'warning');
                return;
            }

            // Convertir tiempos a horas (0-23)
            const startHour = parseTimeToHour(startTimeInput);
            const endHour = parseTimeToHour(endTimeInput);

            console.log('Datos del formulario:', {
                coin: selectedCoin,
                startTime: startTimeInput,
                endTime: endTimeInput,
                startHour: startHour,
                endHour: endHour,
                horasDiferencia: horasDiferencia
            });

            mostrarGraficoRegresion(selectedCoin, startHour, endHour);
        });
    }

    // Mostrar gráfico inicial cuando cargue la página
    function mostrarGraficoInicial() {
        // Placeholder más informativo para regresión
        if (regressionGraphContainer) {
            regressionGraphContainer.innerHTML = `
                <div class="placeholder-state-container text-center p-4" style="min-height: 300px;">
                    <div class="mb-3">
                        <i class="bi bi-graph-up text-muted" style="font-size: 3rem;"></i>
                    </div>
                    <h5 class="text-muted mb-2">Análisis de Regresión Lineal</h5>
                    <p class="text-muted small mb-3">
                        Selecciona una criptomoneda y define el período de tiempo para generar 
                        un análisis de regresión lineal de los precios históricos.
                    </p>
                    <div class="d-flex justify-content-center gap-2">
                        <span class="badge bg-light text-dark">Análisis estadístico</span>
                        <span class="badge bg-light text-dark">Tendencias de precio</span>
                        <span class="badge bg-light text-dark">Períodos personalizables</span>
                    </div>
                </div>
            `;
        }

        // Placeholder más informativo para comparación
        if (singleGraphContainer) {
            singleGraphContainer.innerHTML = `
                <div class="placeholder-state-container text-center p-4" style="min-height: 300px;">
                    <div class="mb-3">
                        <i class="bi bi-bar-chart-line text-muted" style="font-size: 3rem;"></i>
                    </div>
                    <h5 class="text-muted mb-2">Comparación de Criptomonedas</h5>
                    <p class="text-muted small mb-3">
                        Selecciona múltiples criptomonedas para comparar su rendimiento 
                        en las últimas horas. Los precios se normalizan como porcentajes de cambio.
                    </p>
                    <div class="d-flex justify-content-center gap-2">
                        <span class="badge bg-light text-dark">Múltiples monedas</span>
                        <span class="badge bg-light text-dark">Normalización %</span>
                        <span class="badge bg-light text-dark">1-24 horas</span>
                    </div>
                </div>
            `;
        }
    }

    const updateButton = document.getElementById('btn-update-list');

    if (updateButton) {
        updateButton.addEventListener('click', () => {
            const currency = document.getElementById('divisa')?.value || 'USD';
            const sortBy = document.getElementById('sort-by-select')?.value || 'rank';
            const sortOrder = document.getElementById('sort-order-select')?.value || 'ascending';
            const limit = parseInt(document.getElementById('limit-input')?.value) || 10;
            const offset = parseInt(document.getElementById('offset-input')?.value) || 0;
            const meta = false;

            fetchFilteredPrices(currency, sortBy, sortOrder, limit, offset, false);
        });
    }

    async function fetchFilteredPrices(currency, sortBy, sortOrder, limit, offset, meta) {
        // Mostrar indicador de carga en el botón
        const updateButton = document.getElementById('btn-update-list');
        const originalText = updateButton.innerHTML;

        updateButton.innerHTML = `
            <span class="spinner-border spinner-border-sm me-2" role="status"></span>
            Actualizando...
        `;
        updateButton.disabled = true;

        // Mostrar SOLO el icono de carga en lugar de la lista
        pricesContainer.innerHTML = crearIndicadorCarga(
            'large',
            'Aplicando filtros...',
            '250px'
        );

        try {
            const res = await fetch('http://34.31.219.176:8080/api/prices/latest', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    currency,
                    sort: sortBy,
                    order: sortOrder,
                    limit,
                    offset,
                    meta
                })
            });

            const data = res.ok ? await res.json() : mockData;

            // Delay para mostrar la animación
            setTimeout(() => {
                renderPrices(data);
                populateCheckboxes(data);
                populateRegressionSelect(data);

                // Restaurar botón
                updateButton.innerHTML = originalText;
                updateButton.disabled = false;

                // Mostrar notificación de éxito
                mostrarAlerta('Lista actualizada correctamente', 'success');
            }, 600);

        } catch (err) {
            console.error("Error al cargar datos filtrados:", err);

            setTimeout(() => {
                renderPrices(mockData);
                populateCheckboxes(mockData);
                populateRegressionSelect(mockData);

                // Restaurar botón
                updateButton.innerHTML = originalText;
                updateButton.disabled = false;

                // Mostrar error
                mostrarAlerta('Error al actualizar. Mostrando datos de ejemplo.', 'warning');
            }, 600);
        }
    }

    // Inicializar valores por defecto para los inputs de tiempo
    function inicializarHorariosDefault() {
        const startTimeInput = document.getElementById('regression-start-time');
        const endTimeInput = document.getElementById('regression-end-time');

        // Establecer valores por defecto: 7:00 AM a 7:00 PM
        if (startTimeInput) startTimeInput.value = '07:00';
        if (endTimeInput) endTimeInput.value = '19:00';
    }

    // Carga inicial
    fetchAndRenderPrices();
    inicializarHorariosDefault();
});