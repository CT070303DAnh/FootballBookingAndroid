[CmdletBinding()]
param(
    [ValidateSet('All','Backend','Android')]
    [string]$Suite = 'All',
    [switch]$FullAndroid,
    [switch]$Install
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program exited with code $LASTEXITCODE" }
}

function Invoke-BackendTests {
    Push-Location "$root/backend"
    $oldHost = $env:FIRESTORE_EMULATOR_HOST
    try {
        # Never run the destructive emulator fixtures as part of unit tests.
        $env:FIRESTORE_EMULATOR_HOST = $null
        $python = '.venv/Scripts/python.exe'
        if ($Install) {
            if (!(Test-Path $python)) { Invoke-Checked python @('-m','venv','.venv') }
            Invoke-Checked $python @('-m','pip','install','--require-hashes','-r','requirements.lock')
        }
        if (!(Test-Path $python)) { $python = 'python' }
        Invoke-Checked $python @('-m','unittest','discover','-s','tests','-v')
    } finally {
        $env:FIRESTORE_EMULATOR_HOST = $oldHost
        Pop-Location
    }
}

function Get-TestDependency($Name, $Url, $Hash) {
    if (!(Test-Path $Name)) {
        Invoke-WebRequest -UseBasicParsing -Uri $Url -OutFile "$Name.part"
        if ((Get-FileHash "$Name.part").Hash -ne $Hash) { throw "Invalid download: $Name" }
        Move-Item "$Name.part" $Name
    }
    if ((Get-FileHash $Name).Hash -ne $Hash) { throw "Invalid cache: $PWD/$Name" }
    if ($Name.EndsWith('.zip')) {
        $folder = [IO.Path]::GetFileNameWithoutExtension($Name)
        Expand-Archive $Name $folder -Force
        return "$folder/classes.jar"
    }
    return $Name
}

function Invoke-JvmTests {
    $cache = New-Item -ItemType Directory -Force "$root/app/build/unit-check"
    Push-Location $cache.FullName
    try {
        $maven = 'https://repo.maven.apache.org/maven2'
        $firebase = 'https://dl.google.com/dl/android/maven2/com/google/firebase'
        # Firebase BoM 33.1.2. Use the actual annotations shipped in the AARs.
        $jars = @(
            Get-TestDependency junit.jar "$maven/junit/junit/4.13.2/junit-4.13.2.jar" 8E495B634469D64FB8ACFA3495A065CBACC8A0FFF55CE1E31007BE4C16DC57D3
            Get-TestDependency hamcrest.jar "$maven/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar" 66FDEF91E9739348DF7A096AA384A5685F4E875584CCE89386A7A47251C4D8E9
            Get-TestDependency firebase-common.zip "$firebase/firebase-common/21.0.0/firebase-common-21.0.0.aar" 379287D7171371512493681B398E78C341B333CF974EE81A18B1D56E7C2E385D
            Get-TestDependency firebase-firestore.zip "$firebase/firebase-firestore/25.0.0/firebase-firestore-25.0.0.aar" 93EDD79B12E407BFEE8767A6F95231948E7D724FDB8D3E450EE3ACA4F7C74160
        )
        $classpath = $jars -join [IO.Path]::PathSeparator
        $package = 'com/example/footballbooking'
        $models = 'data/model/Booking','data/model/TimeSlot','utils/Constants','utils/RevenuePolicy','security/AesGcmCore','ui/auth/RoleDestination'
        $tests = 'data/model/BookingStateTest','data/model/TimeSlotBoundaryTest','data/model/TimeSlotTest',
                 'utils/RevenuePolicyTest','security/AesGcmCoreTest'
        $sources = @($models | ForEach-Object { "$root/app/src/main/java/$package/$_.java" })
        $sources += @($tests | ForEach-Object { "$root/app/src/test/java/$package/$_.java" })
        $sources += "$root/tests/auth/RoleDestinationCheck.java"
        $classes = @($tests | ForEach-Object { "$package/$_".Replace('/','.') })
        Invoke-Checked javac (@('-encoding','UTF-8','-cp',$classpath,'-d','classes') + $sources)
        Invoke-Checked java @('-cp','classes','RoleDestinationCheck')
        Invoke-Checked java (@('-cp',"classes;$classpath",'org.junit.runner.JUnitCore') + $classes)
    } finally { Pop-Location }
}

$failed = @()
if ($Suite -ne 'Android') {
    try { Invoke-BackendTests } catch { Write-Warning $_; $failed += 'Backend' }
}
if ($Suite -ne 'Backend') {
    try {
        if ($FullAndroid) {
            Invoke-Checked "$root/gradlew.bat" @('-p',$root,':app:testDebugUnitTest')
        } else {
            Write-Host 'Running JVM subset (use -FullAndroid for Gradle)'
            Invoke-JvmTests
        }
    } catch { Write-Warning $_; $failed += 'Android' }
}
if ($failed) { throw "Failed suites: $($failed -join ', ')" }
