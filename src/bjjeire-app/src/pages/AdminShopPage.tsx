import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { createProduct } from '@/features/merch-admin/api/merch-admin-api'
import { ADMIN_PRODUCTS_KEY } from '@/features/merch-admin/api/query-keys'
import { AdminOrderList } from '@/features/merch-admin/components/admin-order-list'
import { AdminProductList } from '@/features/merch-admin/components/admin-product-list'
import { DeliveryFeeForm } from '@/features/merch-admin/components/delivery-fee-form'
import { ShopAdminTabs } from '@/features/merch-admin/components/shop-admin-tabs'
import { ProductForm } from '@/features/merch-admin/components/product-form'
import { problemMessage } from '@/features/merch-admin/utils/problem-message'
import { emptyProductForm } from '@/features/merch-admin/utils/product-form'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.merchAdmin

/** Front desk views and dispatches orders, and nothing else in the shop (FR-001a, #9103). */
const OrdersOnly = function OrdersOnly(): JSX.Element {
  return (
    <div className="space-y-8">
      <h1 className="display-expanded text-3xl font-bold text-fg">
        {uiContent.admin.tabs.shop}
      </h1>
      <AdminOrderList />
    </div>
  )
}

const AdminShop = function AdminShop(): JSX.Element {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)
  const create = useMutation({
    mutationFn: createProduct,
    onSuccess: created => {
      void queryClient.invalidateQueries({ queryKey: ADMIN_PRODUCTS_KEY })
      void navigate(paths.adminShopProduct.getHref(created.id))
    },
    onError: failure => setError(problemMessage(failure)),
  })

  const products = (
    <div className="space-y-10">
      <AdminProductList />
      <section aria-labelledby="create-product-heading" className="space-y-4">
        <h2 id="create-product-heading" className="text-xl font-bold text-fg">
          {copy.create.heading}
        </h2>
        <p className="text-sm text-fg-subtle">{copy.create.intro}</p>
        <ProductForm
          initialValues={emptyProductForm()}
          submitLabel={copy.create.submit}
          savingLabel={copy.create.saving}
          isSaving={create.isPending}
          error={error}
          onSubmit={command => {
            setError(null)
            create.mutate(command)
          }}
        />
      </section>
    </div>
  )

  return (
    <div className="space-y-8">
      <h1 className="display-expanded text-3xl font-bold text-fg">
        {copy.listTitle}
      </h1>
      <ShopAdminTabs
        panels={{
          products,
          orders: <AdminOrderList />,
          settings: <DeliveryFeeForm />,
        }}
      />
    </div>
  )
}

const ShopForRole = function ShopForRole(): JSX.Element {
  const staff = useStaff()
  return mayUse(staff, 'shopManage') ? <AdminShop /> : <OrdersOnly />
}

/** The organiser's shop admin: products (User Story 4), orders (User Story 5) and the delivery fee. The sales dashboard is the admin area's own tab (AdminShopDashboardPage). */
export default function AdminShopPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="shop">
      <ShopForRole />
    </AdminFrame>
  )
}
