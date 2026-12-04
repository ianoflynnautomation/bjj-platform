import type { JSX } from 'react'
import { ListPageHeader } from '@/components/ui/page-header/list-page-header'
import { CompetitionsPageTestIds } from '@/constants/competitionDataTestIds'
import { uiContent } from '@/config/ui-content'

const { pageTitle } = uiContent.competitions

/** The Competitions page's heading (#9006). */
export const CompetitionsPageHeader =
  function CompetitionsPageHeader(): JSX.Element {
    return (
      <ListPageHeader
        title={pageTitle.all}
        titleAs="h1"
        showTotal={false}
        testIds={{
          root: CompetitionsPageTestIds.HEADER,
          title: CompetitionsPageTestIds.HEADER_TITLE,
          total: CompetitionsPageTestIds.HEADER_TOTAL,
        }}
      />
    )
  }
