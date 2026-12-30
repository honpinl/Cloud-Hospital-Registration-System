import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore, defaultStaffPath } from '../stores/auth'

const routes = [
  { path: '/login', name: 'portal-login', component: () => import('../pages/portal/PortalLogin.vue') },
  {
    path: '/',
    component: () => import('../layouts/PortalLayout.vue'),
    children: [
      { path: '', name: 'portal-home', component: () => import('../pages/portal/PortalHome.vue') },
      { path: 'booking/:hospitalId', name: 'portal-booking', component: () => import('../pages/portal/PortalBooking.vue') },
      { path: 'my-registrations', name: 'portal-registrations', component: () => import('../pages/portal/PortalMyRegistrations.vue'), meta: { requiresPublic: true } },
      { path: 'my-visits', name: 'portal-my-visits', component: () => import('../pages/portal/PortalMyVisits.vue'), meta: { requiresPublic: true } },
      { path: 'my-settlements', name: 'portal-settlements', component: () => import('../pages/portal/PortalMySettlements.vue'), meta: { requiresPublic: true } },
      { path: 'notifications', name: 'portal-notifications', component: () => import('../pages/portal/PortalNotifications.vue'), meta: { requiresPublic: true } },
      { path: 'replacement-offers', name: 'portal-replacement-offers', component: () => import('../pages/portal/PortalReplacementOffers.vue'), meta: { requiresPublic: true } },
      { path: 'patients', name: 'portal-patients', component: () => import('../pages/portal/PortalPatients.vue'), meta: { requiresPublic: true } },
      { path: 'hospitals', redirect: '/real-hospitals' },
      { path: 'hospitals/:id', redirect: (to) => `/real-hospitals/${to.params.id}` },
      { path: 'real-hospitals', name: 'portal-real-hospitals', component: () => import('../pages/portal/PortalRealHospitals.vue') },
      { path: 'real-hospitals/:id', name: 'portal-real-hospital-detail', component: () => import('../pages/portal/PortalRealHospitalDetail.vue') },
      { path: 'account', name: 'portal-account', component: () => import('../pages/portal/PortalAccount.vue'), meta: { requiresPublic: true } },
      { path: 'preferences', name: 'portal-preferences', component: () => import('../pages/portal/PortalPreferences.vue') }
    ]
  },
  {
    path: '/staff/login',
    redirect: (to) => ({ path: '/login', query: { ...to.query, mode: 'staff' } })
  },
  {
    path: '/staff',
    component: () => import('../layouts/StaffLayout.vue'),
    meta: { requiresStaff: true },
    redirect: () => defaultStaffPath(useAuthStore().menus),
    children: [
      { path: 'cashier/schedules', name: 'cashier-schedules', component: () => import('../pages/staff/CashierSchedules.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'cashier/patients', name: 'cashier-patients', component: () => import('../pages/staff/CashierPatients.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'cashier/registration', name: 'cashier-registration', component: () => import('../pages/staff/CashierRegistration.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'cashier/settlements', name: 'cashier-settlements', component: () => import('../pages/staff/CashierSettlements.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'cashier/refunds', name: 'cashier-refunds', component: () => import('../pages/staff/CashierRefunds.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'cashier/receipts', name: 'cashier-receipts', component: () => import('../pages/staff/CashierReceipts.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'cashier/replacements', name: 'cashier-replacements', component: () => import('../pages/staff/CashierReplacements.vue'), meta: { requiresStaff: true, roles: ['REGISTRATION_CASHIER'] } },
      { path: 'admin/staff', name: 'admin-staff', component: () => import('../pages/staff/AdminStaff.vue'), meta: { requiresStaff: true, roles: ['ROOT'] } },
      { path: 'admin/roles', name: 'admin-roles', component: () => import('../pages/staff/AdminRoles.vue'), meta: { requiresStaff: true, roles: ['ROOT'] } },
      { path: 'admin/logs', name: 'admin-logs', component: () => import('../pages/staff/AdminLogs.vue'), meta: { requiresStaff: true, roles: ['ROOT'] } },
      { path: 'admin/dashboard', name: 'admin-dashboard', component: () => import('../pages/staff/AdminDashboard.vue'), meta: { requiresStaff: true, roles: ['ROOT'] } },
      { path: 'admin/schedules', name: 'admin-schedules', component: () => import('../pages/staff/AdminSchedules.vue'), meta: { requiresStaff: true, roles: ['ROOT'] } },
      { path: 'admin/tech-items', name: 'admin-tech-items', component: () => import('../pages/staff/AdminTechItems.vue'), meta: { requiresStaff: true, roles: ['ROOT'] } },
      { path: 'tech/workbench', name: 'tech-workbench', component: () => import('../pages/staff/TechWorklist.vue'), meta: { requiresStaff: true, roles: ['CHECK_DOCTOR', 'LAB_DOCTOR', 'TREATMENT_DOCTOR'] } },
      { path: 'reports', name: 'staff-reports', component: () => import('../pages/staff/ReportCenter.vue'), meta: { requiresStaff: true, roles: ['OUTPATIENT_DOCTOR', 'CHECK_DOCTOR', 'LAB_DOCTOR', 'TREATMENT_DOCTOR'] } },
      { path: 'pharmacy/reviews', name: 'pharmacist-review', component: () => import('../pages/staff/PrescriptionReviewCenter.vue'), meta: { requiresStaff: true, roles: ['PHARMACIST'] } },
      { path: 'doctor/summaries', name: 'doctor-summaries', component: () => import('../pages/staff/DoctorCareCenter.vue'), meta: { requiresStaff: true, roles: ['OUTPATIENT_DOCTOR'] } },
      { path: 'doctor/workbench', name: 'outpatient-workbench', component: () => import('../pages/staff/OutpatientWaiting.vue'), meta: { requiresStaff: true, roles: ['OUTPATIENT_DOCTOR'] } },
      { path: 'doctor/consultation/:registrationId', name: 'outpatient-consultation', component: () => import('../pages/staff/OutpatientConsultation.vue'), meta: { requiresStaff: true, roles: ['OUTPATIENT_DOCTOR'] } },
      { path: 'pharmacy/workbench', name: 'pharmacy-workbench', component: () => import('../pages/staff/PharmacyWorkbench.vue'), meta: { requiresStaff: true, roles: ['PHARMACIST'] } },
      { path: 'placeholder', name: 'staff-placeholder', component: () => import('../pages/staff/StaffPlaceholder.vue'), meta: { requiresStaff: true } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.requiresPublic && !auth.isPublic) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresStaff) {
    if (!auth.isStaff) {
      return { path: '/staff/login', query: { redirect: to.fullPath } }
    }
    const roles = to.meta.roles as string[] | undefined
    if (roles && roles.length && !roles.includes(auth.roleCode)) {
      const fallback = defaultStaffPath(auth.menus)
      if (fallback !== to.path) return { path: fallback }
    }
  }
  return true
})

export default router
