import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { createCompetition } from '@/features/competition-admin/api/competition-admin-api'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { ADMIN_COMPETITIONS_KEY } from '@/features/competition-admin/api/query-keys'
import { AdminCompetitionList } from '@/features/competition-admin/components/admin-competition-list'
import { CompetitionForm } from '@/features/competition-admin/components/competition-form'
import { problemMessage } from '@/features/competition-admin/utils/problem-message'
import { emptyCompetitionForm } from '@/features/competition-admin/utils/competition-form'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { useStaff } from '@/features/staff/hooks/useStaff'
import { mayUse } from '@/features/staff/utils/staff-access'

const copy = uiContent.competitionAdmin

const AdminCompetitions = function AdminCompetitions(): JSX.Element {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [error, setError] = useState<string | null>(null)
  // A coach views competitions; only owner and manager create them (#9103).
  const manage = mayUse(useStaff(), 'competitionsManage')
  const create = useMutation({
    mutationFn: createCompetition,
    onSuccess: created => {
      void queryClient.invalidateQueries({
        queryKey: ADMIN_COMPETITIONS_KEY,
      })
      void navigate(paths.adminCompetition.getHref(created.id))
    },
    onError: failure => setError(problemMessage(failure)),
  })

  return (
    <div className="space-y-10">
      <h1 className="display-expanded text-3xl font-bold text-fg">
        {copy.listTitle}
      </h1>
      <AdminCompetitionList />
      {manage && (
        <section
          aria-labelledby="create-competition-heading"
          className="space-y-4"
        >
          <h2
            id="create-competition-heading"
            className="text-xl font-bold text-fg"
          >
            {copy.create.heading}
          </h2>
          <CompetitionForm
            initialValues={emptyCompetitionForm()}
            initialDivisions={[]}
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
      )}
    </div>
  )
}

export default function AdminCompetitionsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  return (
    <AdminFrame signInMessage={copy.signIn.message} area="competitions">
      <AdminCompetitions />
    </AdminFrame>
  )
}
