import { defineConfig, type DefaultTheme } from 'vitepress'

const base = '/CreateCraftedBeginning/'
const repository = 'https://github.com/BadPig03/CreateCraftedBeginning'

function sidebar(english: boolean): DefaultTheme.Sidebar {
  const prefix = english ? '/en' : ''

  return {
    [`${prefix}/developers/`]: [
      { text: english ? 'For Developers' : '面向开发者', link: `${prefix}/developers/` },
      {
        text: 'KubeJS',
        items: [
          {
            text: english ? 'Gas Registration' : '气体注册',
            link: `${prefix}/developers/kubejs/gas-registration`
          },
          {
            text: english ? 'Gas Tags' : '气体标签',
            link: `${prefix}/developers/kubejs/gas-tags`
          },
          {
            text: english ? 'Recipe Basics' : '配方基础',
            items: [
              {
                text: english ? 'Gas Inputs and Outputs' : '气体原料与产物',
                link: `${prefix}/developers/kubejs/gas-inputs-and-outputs`
              },
              {
                text: english ? 'Item Outputs' : '物品产物',
                link: `${prefix}/developers/kubejs/item-outputs`
              }
            ]
          },
          {
            text: english ? 'Machine Recipes' : '机器配方',
            items: [
              {
                text: english ? 'Gas Exchange Chamber' : '气体交换室',
                link: `${prefix}/developers/kubejs/gas-exchange-chamber`
              },
              {
                text: english ? 'Airtight Forging Press' : '气密锻造机',
                link: `${prefix}/developers/kubejs/forging-press`
              },
              {
                text: english ? 'Airtight Reactor Kettle' : '气密反应釜',
                link: `${prefix}/developers/kubejs/reactor-kettle`
              },
              {
                text: english ? 'Airtight Fractionation Tower' : '气密分离塔',
                link: `${prefix}/developers/kubejs/fractionation-tower`
              },
              {
                text: english ? 'Breeze Chamber Feeding' : '旋风人蓄风室投喂',
                link: `${prefix}/developers/kubejs/breeze-chamber`
              },
              {
                text: english ? 'Breeze Chamber Gas Conversion' : '旋风人蓄风室气体转换',
                link: `${prefix}/developers/kubejs/breeze-chamber-gas-conversion`
              },
              {
                text: english ? 'Breeze Cooler' : '旋风人冷却室',
                link: `${prefix}/developers/kubejs/breeze-cooler`
              },
              {
                text: english ? 'Airflow Precipitation' : '气流析出',
                link: `${prefix}/developers/kubejs/airflow-precipitation`
              },
              {
                text: english ? 'Chilled Mixing' : '低温搅拌',
                link: `${prefix}/developers/kubejs/chilled-mixing`
              },
              {
                text: english ? 'Chilled Compacting' : '低温压制',
                link: `${prefix}/developers/kubejs/chilled-compacting`
              },
              {
                text: english ? 'Bulk Chilling' : '批量冰镇',
                link: `${prefix}/developers/kubejs/chilling`
              }
            ]
          },
          {
            text: english ? 'Device Handlers' : '设备处理器',
            items: [
              {
                text: english ? 'Pressure Profiles' : '压力档位',
                link: `${prefix}/developers/kubejs/pressure-profiles`
              },
              {
                text: english ? 'Block Gas Injection' : '方块注气',
                link: `${prefix}/developers/kubejs/block-gas-injection`
              },
              {
                text: english ? 'Airtight Engine' : '气密引擎',
                link: `${prefix}/developers/kubejs/airtight-engine`
              },
              {
                text: english ? 'Tesla Turbine' : '特斯拉涡轮机',
                link: `${prefix}/developers/kubejs/tesla-turbine`
              },
              {
                text: english ? 'Thermoregulator' : '温控器',
                link: `${prefix}/developers/kubejs/thermoregulator`
              },
              {
                text: english ? 'Airtight Extend Arm' : '气密伸缩臂',
                link: `${prefix}/developers/kubejs/airtight-extend-arm`
              },
              {
                text: english ? 'Airtight Armor' : '气密盔甲',
                link: `${prefix}/developers/kubejs/airtight-armor`
              },
              {
                text: english ? 'Airtight Handheld Drill' : '气密手持钻',
                link: `${prefix}/developers/kubejs/airtight-handheld-drill`
              },
              {
                text: english ? 'Upgrade Materials' : '升级材料',
                link: `${prefix}/developers/kubejs/upgrade-materials`
              },
              {
                text: english ? 'Airtight Cannon' : '气密加农炮',
                link: `${prefix}/developers/kubejs/airtight-cannon`
              },
              {
                text: english ? 'Cannon Balloon Effects' : '加农炮气球效果',
                link: `${prefix}/developers/kubejs/cannon-balloon-effects`
              },
              {
                text: english ? 'Weather Flares' : '天气弹',
                link: `${prefix}/developers/kubejs/weather-flares`
              },
              {
                text: english ? 'Gas Release Effects' : '气体释放效果',
                link: `${prefix}/developers/kubejs/gas-release`
              },
              {
                text: english ? 'Atmospheric Intake and Pressure' : '大气抽气与环境压力',
                link: `${prefix}/developers/kubejs/atmosphere-provider`
              },
              {
                text: english ? 'Amethyst Capture Cage' : '紫晶捕捉笼',
                link: `${prefix}/developers/kubejs/amethyst-capture-cage`
              }
            ]
          }
        ]
      }
    ],
    [`${prefix}/`]: [
      {
        text: english ? 'For Players' : '面向玩家',
        items: [
          { text: english ? 'Getting started' : '快速开始', link: `${prefix}/guide/getting-started` }
        ]
      }
    ]
  }
}

export default defineConfig({
  title: 'Create Crafted Beginning Wiki',
  description: 'Create Crafted Beginning的中英文玩法指南与机制参考。',
  base,
  srcDir: 'src',
  cleanUrls: false,
  markdown: { math: true },
  head: [['link', { rel: 'icon', type: 'image/png', href: `${base}assets/breeze-chamber-cover.png` }]],
  sitemap: { hostname: `https://badpig03.github.io${base}` },
  locales: {
    root: {
      label: '简体中文',
      lang: 'zh-CN',
      themeConfig: {
        sidebar: sidebar(false),
        outline: { label: '本页目录', level: [2, 3] },
        docFooter: { prev: '上一篇', next: '下一篇' },
        editLink: { pattern: `${repository}/edit/main/wiki/src/:path`, text: '在 GitHub 上编辑此页' },
        sidebarMenuLabel: '目录',
        skipToContentLabel: '跳至正文',
        returnToTopLabel: '返回顶部',
        darkModeSwitchLabel: '外观',
        lightModeSwitchTitle: '切换到浅色模式',
        darkModeSwitchTitle: '切换到深色模式',
        langMenuLabel: '切换语言',
        notFound: {
          title: '没有找到这一页',
          quote: '这条管路还没有接通。回到首页，换一条路线吧。',
          linkLabel: '前往首页',
          linkText: '返回首页'
        }
      }
    },
    en: {
      label: 'English',
      lang: 'en',
      description: 'Guides and system notes for Create Crafted Beginning.',
      themeConfig: {
        sidebar: sidebar(true),
        outline: { label: 'On this page', level: [2, 3] },
        editLink: { pattern: `${repository}/edit/main/wiki/src/:path`, text: 'Edit this page on GitHub' }
      }
    }
  },
  themeConfig: {
    siteTitle: 'CCB Wiki',
    logo: { src: '/assets/breeze-chamber-cover.png', alt: 'Create Crafted Beginning' },
    socialLinks: [{ icon: 'github', link: repository }],
    search: {
      provider: 'local',
      options: {
        miniSearch: {
          options: {
            tokenize: (text) => {
              const segmenter = new Intl.Segmenter('zh-CN', { granularity: 'word' })
              return [...segmenter.segment(text)]
                .filter((part) => part.isWordLike)
                .map((part) => part.segment)
            }
          }
        },
        locales: {
          root: {
            translations: {
              button: { buttonText: '搜索文档', buttonAriaLabel: '搜索文档' },
              modal: {
                displayDetails: '显示详细内容',
                resetButtonTitle: '清除搜索',
                backButtonTitle: '关闭搜索',
                noResultsText: '没有找到相关内容',
                footer: { selectText: '选择', navigateText: '切换', closeText: '关闭' }
              }
            }
          }
        }
      }
    }
  }
})
