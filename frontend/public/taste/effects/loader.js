// 页面与 taste-skill 运行时的接口：用原生 <script type="module"> 加载，绕开打包器对动态 import 的改写。
// fx.js 及各效果目录原样来自 taste-skill，不改。
import fx from './fx.js'
window.__tasteFx = fx
