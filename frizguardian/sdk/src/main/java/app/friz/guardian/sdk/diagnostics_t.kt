package app.friz.guardian.sdk

object diagnostics_t {
    const val guardian_package = "app.friz.guardian"
    const val guest_runtime_package = "app.friz.guest.runtime"
    const val catalog_authority = "app.friz.guest.catalog"
    const val catalog_permission = "app.friz.guest.permission.READ_CATALOG"
    const val permission = "app.friz.guardian.permission.READ_DIAGNOSTICS"
    const val authority_suffix = ".friz.diagnostics"
    const val snapshot_path = "snapshot"
    const val snapshot_column = "payload"
    const val max_snapshot_bytes = 256 * 1024
}
