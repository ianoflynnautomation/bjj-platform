import '@fontsource-variable/inter'
import '@fontsource-variable/jetbrains-mono'
import './index.css'
import { bootstrap } from './bootstrap'

const root = document.getElementById('root')
if (!root) {
  throw new Error('No root element found')
}

void bootstrap(root)
