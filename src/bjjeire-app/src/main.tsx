import '@fontsource-variable/hanken-grotesk'
import '@fontsource-variable/archivo/wdth.css'
import '@fontsource-variable/jetbrains-mono'
import './index.css'
import { bootstrap } from './bootstrap'

const root = document.getElementById('root')
if (!root) {
  throw new Error('No root element found')
}

void bootstrap(root)
