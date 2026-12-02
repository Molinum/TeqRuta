@echo off
rem Levanta la API de TeqRuta (Flask + SQLite) en Windows.
rem
rem   run.bat            API en el puerto 5000 (crea la base con datos de ejemplo si no existe)
rem   run.bat --reset    borra la base de datos y la vuelve a crear
rem
rem La primera vez crea un entorno virtual (.venv) e instala Flask; necesita Python 3 e internet.
setlocal
cd /d "%~dp0"

if exist ".venv\Scripts\python.exe" goto iniciar

echo ^>^> Creando entorno virtual e instalando dependencias...
where py >nul 2>nul
if %errorlevel%==0 (
    py -3 -m venv .venv
) else (
    python -m venv .venv
)
if not exist ".venv\Scripts\python.exe" (
    echo No se pudo crear el entorno virtual. Verifica que Python 3 este instalado: python --version
    exit /b 1
)
".venv\Scripts\python.exe" -m pip install -q -r requirements.txt
if errorlevel 1 (
    echo No se pudo instalar Flask. Revisa la conexion a internet.
    rmdir /s /q .venv
    exit /b 1
)

:iniciar
".venv\Scripts\python.exe" app.py %*
