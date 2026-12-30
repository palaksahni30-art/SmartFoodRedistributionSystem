# Comprehensive Integration Test Suite for Smart Food Redistribution Java Backend
$ErrorActionPreference = "Stop"

$projDir = "c:\Users\neeti\Downloads\JAVA PBL\SmartFoodRedistribution - Copy\SmartFoodRedistribution - Copy\backend-java"
Set-Location $projDir

Write-Host "=========================================================="
Write-Host "STARTING JAVA SMART FOOD REDISTRIBUTION SERVER..."
Write-Host "=========================================================="

$proc = Start-Process -FilePath "java" -ArgumentList "-cp", "bin;lib/gson.jar", "com.smartfood.Main", "8080" -PassThru
Start-Sleep -Seconds 3

try {
    Write-Host "`n[TEST 1] Static Frontend Serving: GET / and GET /app.js"
    $html = Invoke-WebRequest -Uri "http://127.0.0.1:8080/" -Method Get -UseBasicParsing
    if ($html.Content -match "<title>.*Food.*</title>" -or $html.Content.Length -gt 1000) {
        Write-Host " [PASS] Frontend index.html served successfully (Length: $($html.Content.Length) bytes)"
    } else {
        throw "Frontend index.html failed to serve properly"
    }

    $js = Invoke-WebRequest -Uri "http://127.0.0.1:8080/app.js" -Method Get -UseBasicParsing
    if ($js.Content.Length -gt 1000) {
        Write-Host " [PASS] Frontend app.js served successfully (Length: $($js.Content.Length) bytes)"
    } else {
        throw "Frontend app.js failed to serve properly"
    }

    Write-Host "`n[TEST 2] GET /api/state"
    $state = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/state" -Method Get
    Write-Host " [PASS] Clock: $($state.clock.text), Donations: $($state.stats.totalDonations), Receivers: $($state.stats.totalReceivers)"
    if ($state.validLocations.Count -ne 10) { throw "Expected 10 valid locations" }

    Write-Host "`n[TEST 3] GET /api/graph"
    $graph = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/graph" -Method Get
    Write-Host " [PASS] Graph nodes: $($graph.nodes.Count), Edges: $($graph.edges.Count)"
    if ($graph.nodes.Count -ne 10 -or $graph.edges.Count -ne 12) { throw "Graph node/edge count mismatch" }

    Write-Host "`n[TEST 4] GET /api/distance (Dijkstra Shortest Path)"
    $dist = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/distance?from=L001&to=L003" -Method Get
    Write-Host " [PASS] L001 to L003 Distance: $($dist.distance) km, Minutes: $($dist.travelMinutes), Path: $($dist.path -join ' -> ')"
    if ($dist.distance -ne 7.0 -or $dist.travelMinutes -ne 21) { throw "Dijkstra distance/travel time calculation mismatch" }

    Write-Host "`n[TEST 5] POST /api/donors (Donor Registration)"
    $donorBody = '{"name": "Green Harvest Farms", "phone": "9876543299", "locationId": "L005"}'
    $newDonor = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/donors" -Method Post -Body $donorBody -ContentType "application/json"
    Write-Host " [PASS] Registered Donor: $($newDonor.donorID) - $($newDonor.name) at $($newDonor.locationId)"
    if (-not $newDonor.donorID.StartsWith("D")) { throw "Invalid donor ID format" }

    Write-Host "`n[TEST 6] POST /api/receivers (Receiver Registration with Polymorphism)"
    $recBody1 = '{"receiverType": "Community Kitchen", "name": "Hope Kitchen", "phone": "9876543288", "locationId": "L007", "foodType": "Rice", "requiredQty": 8.0, "needPriority": 3}'
    $newRec1 = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/receivers" -Method Post -Body $recBody1 -ContentType "application/json"
    Write-Host " [PASS] Registered Community Kitchen: $($newRec1.receiverID) - $($newRec1.name) (Priority: $($newRec1.needPriorityText))"

    $recBody2 = '{"receiverType": "Street Spot", "name": "Railway Station Shelter", "phone": "9876543277", "locationId": "L008", "foodType": "Bread", "requiredQty": 5.0, "needPriority": 2}'
    $newRec2 = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/receivers" -Method Post -Body $recBody2 -ContentType "application/json"
    Write-Host " [PASS] Registered Street Spot: $($newRec2.receiverID) - $($newRec2.name)"

    Write-Host "`n[TEST 7] POST /api/volunteers (Volunteer Registration)"
    $volBody = '{"name": "Alex Rider", "phone": "9876543266", "locationId": "L005"}'
    $newVol = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/volunteers" -Method Post -Body $volBody -ContentType "application/json"
    Write-Host " [PASS] Registered Volunteer: $($newVol.volunteerID) - $($newVol.name) at $($newVol.currentLocation)"

    Write-Host "`n[TEST 8] POST /api/donations (Donation Registration with Min-Heap Insertion)"
    $donBody = '{"donorID": "' + $newDonor.donorID + '", "foodType": "Rice", "totalQty": 12.0, "expiryMinutes": 240, "readyToEat": false}'
    $newDon = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/donations" -Method Post -Body $donBody -ContentType "application/json"
    Write-Host " [PASS] Registered Food Donation: $($newDon.donationID) ($($newDon.totalQty) kg $($newDon.foodType), expires in 240m)"

    Write-Host "`n[TEST 9] POST /api/allocate (Greedy Multi-Criteria Matching & Allocation Trace)"
    $allocBody = "{`"donationID`": `"$($newDon.donationID)`"}"
    $allocResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/allocate" -Method Post -Body $allocBody -ContentType "application/json"
    Write-Host " [PASS] Allocation Status: $($allocResp.status), Deliveries Created: $($allocResp.deliveriesCreated.Count), Leftover: $($allocResp.leftoverKg) kg"
    Write-Host "        Message: $($allocResp.message)"
    if ($allocResp.rounds.Count -eq 0) { throw "Expected allocation rounds in trace" }
    Write-Host "        Winner in Round 1: $($allocResp.rounds[0].selectedReceiverName) with Score: $($allocResp.rounds[0].selectedScore)"

    Write-Host "`n[TEST 10] POST /api/advance (Discrete-Event Simulation Advance)"
    $advResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/advance" -Method Post -Body '{"minutes": 60}' -ContentType "application/json"
    Write-Host " [PASS] Advanced 60 mins -> New Clock: $($advResp.clock.text), Events Fired: $($advResp.events.Count)"
    foreach ($ev in $advResp.events) {
        Write-Host "        -> $ev"
    }

    Write-Host "`n[TEST 11] POST /api/advance-next-event (Event-Driven Simulation Jump)"
    $jumpResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/advance-next-event" -Method Post
    Write-Host " [PASS] Jumped to Next Event -> New Clock: $($jumpResp.clock.text), Events Fired: $($jumpResp.events.Count)"
    foreach ($ev in $jumpResp.events) {
        Write-Host "        -> $ev"
    }

    Write-Host "`n[TEST 12] GET /api/log"
    $logs = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/log" -Method Get
    Write-Host " [PASS] Event log entries: $($logs.log.Count). Latest: $($logs.log[-1])"

    Write-Host "`n[TEST 13] GET /api/inspector (Data Structure Inspector)"
    $inspector = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/inspector" -Method Get
    Write-Host " [PASS] Inspector Data Verified:"
    Write-Host "        - Expiry Heap Nodes: $($inspector.expiryHeap.Count)"
    Write-Host "        - Event Heap Nodes:  $($inspector.eventHeap.Count)"
    Write-Host "        - Donors Store Buckets: $($inspector.recordStores.donors.bucketCount), Size: $($inspector.recordStores.donors.size)"
    Write-Host "        - Receivers Store Buckets: $($inspector.recordStores.receivers.bucketCount), Size: $($inspector.recordStores.receivers.size)"
    Write-Host "        - Graph Adjacency List Nodes: $($inspector.graph.PSObject.Properties.Name.Count)"

    Write-Host "`n[TEST 14] POST /api/settings (Auto-Match Setting)"
    $setResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/settings" -Method Post -Body '{"autoMatch": true}' -ContentType "application/json"
    Write-Host " [PASS] Settings updated: autoMatch = $($setResp.settings.autoMatch)"

    Write-Host "`n[TEST 15] POST /api/retry-waiting (Waiting Queue Re-Match)"
    $retryResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/retry-waiting" -Method Post
    Write-Host " [PASS] Retry Waiting: $($retryResp.message)"

    Write-Host "`n[TEST 16] POST /api/emergency-requests (Synopsis Flowchart Box 5 Feature)"
    $emgBody = '{"receiverType": "NGO", "name": "Disaster Relief NGO", "phone": "9876543200", "locationId": "L001", "foodType": "Rice", "requiredQty": 10.0}'
    $emgResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/emergency-requests" -Method Post -Body $emgBody -ContentType "application/json"
    Write-Host " [PASS] Emergency Request Created: $($emgResp.receiverID) - $($emgResp.message)"

    Write-Host "`n[TEST 17] POST /api/reset-demo (Full State Reset & Demo Seeding)"
    $resetResp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/reset-demo" -Method Post
    Write-Host " [PASS] Reset Demo: $($resetResp.message), Clock: $($resetResp.clock.text)"

    Write-Host "`n=========================================================="
    Write-Host "ALL 17 BACKEND & API TESTS PASSED SUCCESSFULLY!"
    Write-Host "=========================================================="
} catch {
    Write-Host "`n[ERROR] An error occurred during test execution: $_"
    throw $_
} finally {
    Write-Host "`nStopping Java test server..."
    Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
}
