package app.friz.space

import app.friz.guardian.catalog.application_t
import app.friz.space.packages.c_guest_package_store

class c_guardian_activity : app.friz.guardian.c_main_activity() {
    private val store by lazy { c_guest_package_store(this) }

    override val uses_local_files = true

    override fun local_applications(): List<application_t> =
        store.packages().map { application_t(it.package_name, it.display_name, it.version_name) }
}
