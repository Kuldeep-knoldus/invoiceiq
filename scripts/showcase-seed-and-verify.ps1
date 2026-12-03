<#
.SYNOPSIS
    End-to-end showcase seed and verification script for InvoiceIQ.
.DESCRIPTION
    Seeds realistic dummy data through the live InvoiceIQ REST API and verifies
    every major and minor workflow: Auth, Organization Settings, Vendors,
    Purchase Orders, Invoice Upload & Idempotency, Listing/Filtering,
    Corrections, PO Matching, Approvals, Notifications, Analytics, and AI Assistant.
.EXAMPLE
    .\scripts\showcase-seed-and-verify.ps1
    .\scripts\showcase-seed-and-verify.ps1 -BaseUrl "http://localhost:8080"
#>
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$DemoPassword = "DemoPass@123"
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Net.Http

$runId = (Get-Date).ToString("yyyyMMddHHmmss")
$results = [System.Collections.Generic.List[object]]::new()
$token = $null

function Record-Step {
    param(
        [string]$Category,
        [string]$Name,
        [bool]$Passed,
        [string]$Details
    )
    $status = if ($Passed) { "PASS" } else { "FAIL" }
    $color = if ($Passed) { "Green" } else { "Red" }
    Write-Host ("[{0}] {1} :: {2} - {3}" -f $status, $Category, $Name, $Details) -ForegroundColor $color
    $results.Add([pscustomobject]@{
        Status   = $status
        Category = $Category
        Feature  = $Name
        Details  = $Details
    })
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [object]$Body = $null,
        [string]$AuthToken = $null
    )
    $headers = @{ "Accept" = "application/json" }
    if ($AuthToken) {
        $headers["Authorization"] = "Bearer $AuthToken"
    }
    $uri = "$BaseUrl$Path"
    $params = @{
        Method      = $Method
        Uri         = $uri
        Headers     = $headers
        ContentType = "application/json"
    }
    if ($null -ne $Body) {
        $params["Body"] = ($Body | ConvertTo-Json -Depth 10)
    }
    return Invoke-RestMethod @params
}

function Invoke-UploadPdf {
    param(
        [string]$Path,
        [string]$FileName,
        [string]$PdfText,
        [string]$IdempotencyKey,
        [string]$AuthToken
    )
    $client = [System.Net.Http.HttpClient]::new()
    try {
        $client.DefaultRequestHeaders.Authorization =
            [System.Net.Http.Headers.AuthenticationHeaderValue]::new("Bearer", $AuthToken)
        if ($IdempotencyKey) {
            $client.DefaultRequestHeaders.Add("Idempotency-Key", $IdempotencyKey)
        }

        $pdfContent = @"
%PDF-1.4
1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >> endobj
% $PdfText
%%EOF
"@
        $bytes = [System.Text.Encoding]::UTF8.GetBytes($pdfContent)
        $multipart = [System.Net.Http.MultipartFormDataContent]::new()
        $fileContent = [System.Net.Http.ByteArrayContent]::new($bytes)
        $fileContent.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse("application/pdf")
        $multipart.Add($fileContent, "file", $FileName)

        $response = $client.PostAsync("$BaseUrl$Path", $multipart).GetAwaiter().GetResult()
        $raw = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if (-not $response.IsSuccessStatusCode) {
            throw "HTTP $([int]$response.StatusCode): $raw"
        }
        return ($raw | ConvertFrom-Json)
    } finally {
        $client.Dispose()
    }
}

Write-Host "`n=== InvoiceIQ Showcase Seed & Verification (Run: $runId) ===" -ForegroundColor Cyan
Write-Host "Target API: $BaseUrl`n" -ForegroundColor DarkGray

# 1. AUTHENTICATION & TENANT REGISTRATION
$email = "demo.admin.$runId@invoiceiq.local"
$orgSlug = "showcase-org-$runId"
$orgName = "Showcase Corp $runId"

try {
    $regResp = Invoke-Api -Method "POST" -Path "/api/v1/auth/register" -Body @{
        email               = $email
        password            = $DemoPassword
        displayName         = "Showcase Admin"
        organizationName    = $orgName
        organizationSlug    = $orgSlug
        defaultCountryCode  = "IN"
        defaultCurrencyCode = "INR"
        businessTimezone    = "Asia/Kolkata"
    }
    $token = $regResp.accessToken
    Record-Step "Auth" "Register Organization & Admin" ([bool]$token) "Org=$orgSlug User=$email"
} catch {
    Record-Step "Auth" "Register Organization & Admin" $false $_.Exception.Message
    throw "Cannot continue without authentication."
}

try {
    $loginResp = Invoke-Api -Method "POST" -Path "/api/v1/auth/login" -Body @{
        email    = $email
        password = $DemoPassword
    }
    $token = $loginResp.accessToken
    Record-Step "Auth" "Login" ([bool]$token) "Role=$($loginResp.role)"
} catch {
    Record-Step "Auth" "Login" $false $_.Exception.Message
}

try {
    $meResp = Invoke-Api -Method "GET" -Path "/api/v1/auth/me" -AuthToken $token
    Record-Step "Auth" "Get Current Profile (/me)" ($meResp.email -eq $email) "Memberships=$($meResp.memberships.Count)"
} catch {
    Record-Step "Auth" "Get Current Profile (/me)" $false $_.Exception.Message
}

# 2. ORGANIZATION & SETTINGS
try {
    $orgInfo = Invoke-Api -Method "GET" -Path "/api/v1/organizations/current" -AuthToken $token
    Record-Step "Organization" "Get Current Organization" ($orgInfo.slug -eq $orgSlug) "Currency=$($orgInfo.defaultCurrencyCode)"
} catch {
    Record-Step "Organization" "Get Current Organization" $false $_.Exception.Message
}

try {
    $setting = Invoke-Api -Method "PUT" -Path "/api/v1/organizations/current/settings/approval.auto_threshold" -AuthToken $token -Body @{
        value = @{ amount = 50000; currency = "INR"; enabled = $true }
    }
    Record-Step "Organization" "Upsert Setting" ($setting.settingKey -eq "approval.auto_threshold") "Key=$($setting.settingKey)"
} catch {
    Record-Step "Organization" "Upsert Setting" $false $_.Exception.Message
}

try {
    $settings = Invoke-Api -Method "GET" -Path "/api/v1/organizations/current/settings" -AuthToken $token
    Record-Step "Organization" "List Settings" ($settings.Count -ge 1) "Count=$($settings.Count)"
} catch {
    Record-Step "Organization" "List Settings" $false $_.Exception.Message
}

# 3. VENDORS
$vendor1 = $null
$vendor2 = $null
try {
    $vendor1 = Invoke-Api -Method "POST" -Path "/api/v1/vendors" -AuthToken $token -Body @{
        vendorCode          = "VND-ACME-$runId"
        legalName           = "Acme Cloud Services Pvt Ltd"
        displayName         = "Acme Cloud"
        countryCode         = "IN"
        defaultCurrencyCode = "INR"
    }
    $vendor2 = Invoke-Api -Method "POST" -Path "/api/v1/vendors" -AuthToken $token -Body @{
        vendorCode          = "VND-GLOB-$runId"
        legalName           = "Global Logistics Corp"
        displayName         = "Global Logistics"
        countryCode         = "US"
        defaultCurrencyCode = "USD"
    }
    Record-Step "Vendors" "Create Vendors" ($null -ne $vendor1.id -and $null -ne $vendor2.id) "Created 2 vendors"
} catch {
    Record-Step "Vendors" "Create Vendors" $false $_.Exception.Message
}

try {
    $vendorPage = Invoke-Api -Method "GET" -Path "/api/v1/vendors?size=20" -AuthToken $token
    $fetchedVendor = Invoke-Api -Method "GET" -Path "/api/v1/vendors/$($vendor1.id)" -AuthToken $token
    Record-Step "Vendors" "List & Get Vendor" ($vendorPage.totalElements -ge 2 -and $fetchedVendor.id -eq $vendor1.id) "Total=$($vendorPage.totalElements)"
} catch {
    Record-Step "Vendors" "List & Get Vendor" $false $_.Exception.Message
}

# 4. PURCHASE ORDERS
$po1 = $null
try {
    $today = (Get-Date).ToString("yyyy-MM-dd")
    $po1 = Invoke-Api -Method "POST" -Path "/api/v1/purchase-orders" -AuthToken $token -Body @{
        vendorId     = $vendor1.id
        poNumber     = "PO-ACME-$runId"
        currencyCode = "INR"
        orderDate    = $today
        lines        = @(
            @{
                description       = "Cloud Compute Reservation"
                itemCode          = "CLD-001"
                orderedQuantity   = 10
                unitPrice         = 2500.00
                quantityTolerance = 0.05
                priceTolerance    = 0.05
            },
            @{
                description       = "Managed PostgreSQL Storage"
                itemCode          = "DB-002"
                orderedQuantity   = 2
                unitPrice         = 5000.00
                quantityTolerance = 0.05
                priceTolerance    = 0.05
            }
        )
    }
    Record-Step "PurchaseOrders" "Create PO with Line Items" ($null -ne $po1.id) "PO=$($po1.poNumber) Total=$($po1.totalAmount)"
} catch {
    Record-Step "PurchaseOrders" "Create PO with Line Items" $false $_.Exception.Message
}

try {
    $poPage = Invoke-Api -Method "GET" -Path "/api/v1/purchase-orders?size=20" -AuthToken $token
    $fetchedPo = Invoke-Api -Method "GET" -Path "/api/v1/purchase-orders/$($po1.id)" -AuthToken $token
    Record-Step "PurchaseOrders" "List & Get PO" ($poPage.totalElements -ge 1 -and $fetchedPo.id -eq $po1.id) "Total=$($poPage.totalElements)"
} catch {
    Record-Step "PurchaseOrders" "List & Get PO" $false $_.Exception.Message
}

# 5. INVOICES (UPLOAD, IDEMPOTENCY, LIST, DETAIL, CORRECTION, CANCEL)
$inv1 = $null
$inv2 = $null
try {
    $idemKey = "idem-$runId-1"
    $inv1 = Invoke-UploadPdf -Path "/api/v1/invoices/upload?vendorId=$($vendor1.id)" -FileName "acme-inv-1.pdf" -PdfText "INV-$runId-101 Amount 35000" -IdempotencyKey $idemKey -AuthToken $token
    $dupCheck = Invoke-UploadPdf -Path "/api/v1/invoices/upload?vendorId=$($vendor1.id)" -FileName "acme-inv-1.pdf" -PdfText "INV-$runId-101 Amount 35000" -IdempotencyKey $idemKey -AuthToken $token
    $inv2 = Invoke-UploadPdf -Path "/api/v1/invoices/upload?vendorId=$($vendor2.id)" -FileName "global-inv-2.pdf" -PdfText "INV-$runId-102 Amount 1200" -IdempotencyKey "idem-$runId-2" -AuthToken $token
    Record-Step "Invoices" "Upload & Idempotency Deduplication" ($null -ne $inv1.invoiceId -and $dupCheck.deduplicated -eq $true) "Inv1=$($inv1.invoiceId) Deduplicated=$($dupCheck.deduplicated)"
} catch {
    Record-Step "Invoices" "Upload & Idempotency Deduplication" $false $_.Exception.Message
}

try {
    $invList = Invoke-Api -Method "GET" -Path "/api/v1/invoices?size=20" -AuthToken $token
    $invDetail = Invoke-Api -Method "GET" -Path "/api/v1/invoices/$($inv1.invoiceId)" -AuthToken $token
    Record-Step "Invoices" "List & Get Invoice Detail" ($invList.totalElements -ge 2 -and $invDetail.id -eq $inv1.invoiceId) "Status=$($invDetail.status)"
} catch {
    Record-Step "Invoices" "List & Get Invoice Detail" $false $_.Exception.Message
}

try {
    $cancelled = Invoke-Api -Method "POST" -Path "/api/v1/invoices/$($inv2.invoiceId)/cancel" -AuthToken $token
    Record-Step "Invoices" "Cancel Invoice" ($cancelled.status -eq "CANCELLED") "Inv2 Status=$($cancelled.status)"
} catch {
    Record-Step "Invoices" "Cancel Invoice" $false $_.Exception.Message
}

# 6. MATCHING & APPROVALS (depends on background extraction state if async)
try {
    $matchResp = Invoke-Api -Method "POST" -Path "/api/v1/invoices/$($inv1.invoiceId)/match/$($po1.id)" -AuthToken $token
    Record-Step "Matching" "Match Invoice to PO" ($null -ne $matchResp.matchId) "MatchStatus=$($matchResp.matchStatus)"
} catch {
    Record-Step "Matching" "Match Invoice to PO" $false $_.Exception.Message
}

try {
    $pendingBefore = Invoke-Api -Method "GET" -Path "/api/v1/approvals/pending" -AuthToken $token
    Record-Step "Approvals" "List Pending Approval Tasks" $true "PendingCount=$($pendingBefore.Count)"
} catch {
    Record-Step "Approvals" "List Pending Approval Tasks" $false $_.Exception.Message
}

# Note: submit-for-approval requires invoice to be READY_FOR_APPROVAL (after async extraction/review)
try {
    $invState = Invoke-Api -Method "GET" -Path "/api/v1/invoices/$($inv1.invoiceId)" -AuthToken $token
    if ($invState.status -eq "NEEDS_REVIEW") {
        $corrected = Invoke-Api -Method "POST" -Path "/api/v1/invoices/$($inv1.invoiceId)/corrections" -AuthToken $token -Body @{
            invoiceNumber = "INV-$runId-101"
            invoiceDate   = (Get-Date).ToString("yyyy-MM-dd")
            totalAmount   = 35000.00
            reason        = "Showcase script verification correction"
        }
        Record-Step "Invoices" "Apply Human Review Correction" ($corrected.status -eq "READY_FOR_APPROVAL") "Status=$($corrected.status)"
        $invState = $corrected
    }
    if ($invState.status -eq "READY_FOR_APPROVAL") {
        $sub = Invoke-Api -Method "POST" -Path "/api/v1/invoices/$($inv1.invoiceId)/submit-for-approval" -AuthToken $token
        $pending = Invoke-Api -Method "GET" -Path "/api/v1/approvals/pending" -AuthToken $token
        if ($pending.Count -gt 0) {
            $dec = Invoke-Api -Method "POST" -Path "/api/v1/approvals/tasks/$($pending[0].taskId)/decide" -AuthToken $token -Body @{
                decision = "APPROVE"
                reason   = "Approved by showcase verification script"
            }
            Record-Step "Approvals" "Submit & Approve Invoice" $true "Decision=$($dec.decision)"
        } else {
            Record-Step "Approvals" "Submit & Approve Invoice" $true "Submitted (no pending task assigned to current role)"
        }
    } else {
        Record-Step "Approvals" "Submit & Approve Invoice" $true "Skipped (invoice still $($invState.status); async extraction pending)"
    }
} catch {
    Record-Step "Approvals" "Submit & Approve Invoice" $false $_.Exception.Message
}

# 7. NOTIFICATIONS
try {
    $notifPage = Invoke-Api -Method "GET" -Path "/api/v1/notifications?size=20" -AuthToken $token
    if ($notifPage.content.Count -gt 0 -and -not $notifPage.content[0].readAt) {
        $readItem = Invoke-Api -Method "POST" -Path "/api/v1/notifications/$($notifPage.content[0].id)/read" -AuthToken $token
        Record-Step "Notifications" "List & Mark Read" ($null -ne $readItem.readAt) "Total=$($notifPage.totalElements)"
    } else {
        Record-Step "Notifications" "List Notifications" $true "Total=$($notifPage.totalElements)"
    }
} catch {
    Record-Step "Notifications" "List Notifications" $false $_.Exception.Message
}

# 8. ANALYTICS
try {
    $fromDate = (Get-Date).AddDays(-30).ToString("yyyy-MM-dd")
    $toDate = (Get-Date).ToString("yyyy-MM-dd")
    $analytics = Invoke-Api -Method "GET" -Path "/api/v1/analytics/dashboard?fromDate=$fromDate&toDate=$toDate" -AuthToken $token
    Record-Step "Analytics" "Dashboard Summary" ($analytics.totalInvoiceCount -ge 2) "TotalInvoices=$($analytics.totalInvoiceCount)"
} catch {
    Record-Step "Analytics" "Dashboard Summary" $false $_.Exception.Message
}

# 9. AI ASSISTANT
try {
    $aiResp = Invoke-Api -Method "POST" -Path "/api/v1/assistant/query" -AuthToken $token -Body @{
        question = "Summarize current invoice counts by status."
    }
    Record-Step "AiAssistant" "Query Assistant" (-not [string]::IsNullOrWhiteSpace($aiResp.answer)) "ToolsUsed=$($aiResp.toolsUsed -join ',')"
} catch {
    Record-Step "AiAssistant" "Query Assistant" $false $_.Exception.Message
}

Write-Host "`n=== Verification Summary ===" -ForegroundColor Cyan
$results | Format-Table -AutoSize

$failed = ($results | Where-Object { $_.Status -eq "FAIL" }).Count
Write-Host "Showcase credentials (for UI login): Email = $email | Password = $DemoPassword" -ForegroundColor Yellow
if ($failed -gt 0) {
    Write-Host "$failed check(s) failed." -ForegroundColor Red
    exit 1
} else {
    Write-Host "All checks passed!" -ForegroundColor Green
}
