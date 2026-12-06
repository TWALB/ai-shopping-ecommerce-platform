<template>
  <div class="merchant-page">
    <el-card>
      <!-- 店铺信息 -->
      <div v-show="activeTab === 'shop'">
        <div class="page-header">
          <h1>店铺设置</h1>
          <p>维护店铺资料与展示信息</p>
        </div>
        <el-descriptions :column="2" border v-if="shop">
            <el-descriptions-item label="店铺名称">{{ shop.shopName }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :type="shop.status === 1 ? 'success' : 'danger'">{{ shop.status === 1 ? '正常' : '冻结' }}</StatusTag>
            </el-descriptions-item>
            <el-descriptions-item label="店铺Logo">
              <el-image v-if="shop.shopLogo" :src="shop.shopLogo" fit="cover" class="shop-img" :preview-src-list="[shop.shopLogo]" preview-teleported />
              <span v-else class="empty-text">未设置</span>
            </el-descriptions-item>
            <el-descriptions-item label="店铺横幅">
              <el-image v-if="shop.shopBanner" :src="shop.shopBanner" fit="cover" class="shop-img" :preview-src-list="[shop.shopBanner]" preview-teleported />
              <span v-else class="empty-text">未设置</span>
            </el-descriptions-item>
            <el-descriptions-item label="店铺简介" :span="2">{{ shop.shopIntro || '暂无简介' }}</el-descriptions-item>
            <el-descriptions-item label="开店时间" :span="2">{{ shop.createdTime?.replace('T', ' ') }}</el-descriptions-item>
          </el-descriptions>

          <el-divider content-position="left">编辑店铺</el-divider>
          <el-form :model="shopForm" label-width="100px" style="max-width: 560px">
            <el-form-item label="店铺名称">
              <el-input v-model="shopForm.shopName" maxlength="50" />
            </el-form-item>
            <el-form-item label="店铺Logo URL">
              <el-input v-model="shopForm.shopLogo" placeholder="https://..." />
            </el-form-item>
            <el-form-item label="店铺横幅 URL">
              <el-input v-model="shopForm.shopBanner" placeholder="https://..." />
            </el-form-item>
            <el-form-item label="店铺简介">
              <el-input v-model="shopForm.shopIntro" type="textarea" :rows="3" maxlength="500" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="savingShop" @click="saveShop">保存修改</el-button>
            </el-form-item>
          </el-form>
        </div>

        <!-- 商品管理 -->
        <div v-show="activeTab === 'products'">
          <div class="page-header">
            <h1>商品管理</h1>
            <p>管理商品信息、库存与上下架状态</p>
          </div>
          <FilterBar>
            <el-radio-group v-model="productStatus" @change="loadProducts">
              <el-radio-button :value="''">全部</el-radio-button>
              <el-radio-button :value="0">草稿</el-radio-button>
              <el-radio-button :value="1">已上架</el-radio-button>
              <el-radio-button :value="2">已下架</el-radio-button>
            </el-radio-group>
            <el-button type="primary" class="right" @click="openProductDialog()">+ 发布商品</el-button>
          </FilterBar>

          <div v-if="productError" class="state-error">
            <p>{{ productError }}</p>
            <el-button link type="primary" @click="loadProducts">重新加载</el-button>
          </div>
          <el-table v-else :data="products" v-loading="productLoading">
            <template #empty>
              <div class="table-empty">
                <p>还没有商品</p>
                <el-button link type="primary" @click="openProductDialog()">发布第一个商品</el-button>
              </div>
            </template>
            <el-table-column label="商品" min-width="220">
              <template #default="{ row }">
                <div class="prod-cell">
                  <FallbackImage :src="row.mainImage" fit="cover" class="prod-img" />
                  <span>{{ row.productName }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="price" label="售价" width="90">
              <template #default="{ row }">¥{{ row.price }}</template>
            </el-table-column>
            <el-table-column prop="stock" label="库存" width="80" />
            <el-table-column prop="sales" label="销量" width="80" />
            <el-table-column prop="skuCount" label="SKU数" width="80" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag :type="row.status === 1 ? 'success' : 'info'">
                  {{ statusText(row.status) }}
                </StatusTag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="210" fixed="right">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="openProductDialog(row)">编辑</el-button>
                <el-button v-if="row.status !== 1" size="small" link type="primary" @click="toggleStatus(row, 1)">上架</el-button>
                <el-button v-if="row.status === 1" size="small" link @click="toggleStatus(row, 2)">下架</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination v-if="productTotal > 0" class="pager" background layout="prev, pager, next, total"
                         :total="productTotal" :page-size="productPageSize" v-model:current-page="productPageNum"
                         @current-change="loadProducts" />
        </div>

        <!-- 订单发货 -->
        <div v-show="activeTab === 'orders'">
          <div class="page-header">
            <h1>订单管理</h1>
            <p>查看订单信息并处理待发货订单</p>
          </div>
          <FilterBar>
            <el-radio-group v-model="orderStatus" @change="loadOrders">
              <el-radio-button :value="''">全部</el-radio-button>
              <el-radio-button :value="0">待付款</el-radio-button>
              <el-radio-button :value="1">待发货</el-radio-button>
              <el-radio-button :value="2">待收货</el-radio-button>
              <el-radio-button :value="3">已完成</el-radio-button>
              <el-radio-button :value="4">已取消</el-radio-button>
            </el-radio-group>
          </FilterBar>

          <div v-if="orderError" class="state-error">
            <p>{{ orderError }}</p>
            <el-button link type="primary" @click="loadOrders">重新加载</el-button>
          </div>
          <el-table v-else :data="orders" v-loading="orderLoading">
            <template #empty>
              <div class="table-empty"><p>该状态下还没有订单</p></div>
            </template>
            <el-table-column label="订单" min-width="180">
              <template #default="{ row }">
                <div class="order-cell">
                  <FallbackImage :src="row.firstImage" fit="cover" class="order-img" />
                  <div>
                    <div class="order-no">{{ row.orderNo }}</div>
                    <div class="order-time">{{ row.createdTime?.replace('T', ' ') }}</div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="itemCount" label="件数" width="70" />
            <el-table-column prop="payAmount" label="实付" width="100">
              <template #default="{ row }">¥{{ row.payAmount }}</template>
            </el-table-column>
            <el-table-column label="收货人" min-width="150">
              <template #default="{ row }">
                <div>{{ row.receiverName }} {{ row.receiverPhone }}</div>
                <div class="order-addr">{{ row.receiverAddress }}</div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag :status="row.status">{{ orderStatusText(row.status) }}</StatusTag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status === 1" link type="primary" size="small" @click="openDeliver(row)">发货</el-button>
                <span v-else class="empty-text">—</span>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination v-if="orderTotal > 0" class="pager" background layout="prev, pager, next, total"
                         :total="orderTotal" :page-size="orderPageSize" v-model:current-page="orderPageNum"
                         @current-change="loadOrders" />
        </div>

        <!-- 经营统计 -->
        <div v-show="activeTab === 'stats'">
          <div class="page-header">
            <h1>经营统计</h1>
            <p>查看店铺销售表现与热销商品</p>
          </div>
          <div v-if="statsError" class="state-error">
            <p>{{ statsError }}</p>
            <el-button link type="primary" @click="loadStats">重新加载</el-button>
          </div>
          <div v-else v-loading="statsLoading">
          <el-row :gutter="16">
            <el-col :xs="12" :sm="12" :md="12" :lg="6">
              <StatCard label="累计销量(件)" :value="stats.totalSales || 0" icon="Goods" />
            </el-col>
            <el-col :xs="12" :sm="12" :md="12" :lg="6">
              <StatCard label="累计销售额(¥)" :value="stats.totalAmount || 0" :precision="2" icon="Money" />
            </el-col>
            <el-col :xs="12" :sm="12" :md="12" :lg="6">
              <StatCard label="今日销售额(¥)" :value="stats.todayAmount || 0" :precision="2" icon="TrendCharts" />
            </el-col>
            <el-col :xs="12" :sm="12" :md="12" :lg="6">
              <StatCard label="待发货订单" :value="stats.pendingShipCount || 0" icon="Van" />
            </el-col>
          </el-row>
          <el-card class="block" v-if="stats.topProducts?.length">
            <template #header><b>热销商品 Top5</b></template>
            <el-table :data="stats.topProducts">
              <el-table-column prop="productName" label="商品" min-width="200" />
              <el-table-column prop="sales" label="销量" width="100" />
              <el-table-column prop="amount" label="销售额(¥)" width="140">
                <template #default="{ row }">¥{{ row.amount }}</template>
              </el-table-column>
            </el-table>
          </el-card>
          <el-empty v-else description="还没有销售数据，出单后会出现在这里" style="margin-top: 24px" />
          </div>
        </div>

        <!-- 客户咨询/投诉 -->
        <div v-show="activeTab === 'complaints'">
          <div class="page-header">
            <h1>客户咨询/投诉</h1>
            <p>查看客户反馈并及时回复</p>
          </div>
          <FilterBar>
            <el-radio-group v-model="cpStatus" @change="loadComplaints">
              <el-radio-button :value="''">全部</el-radio-button>
              <el-radio-button :value="0">待处理</el-radio-button>
              <el-radio-button :value="1">已回复</el-radio-button>
            </el-radio-group>
          </FilterBar>

          <div v-if="cpError" class="state-error">
            <p>{{ cpError }}</p>
            <el-button link type="primary" @click="loadComplaints">重新加载</el-button>
          </div>
          <el-table v-else :data="complaints" v-loading="cpLoading">
            <template #empty>
              <div class="table-empty"><p>该状态下没有咨询或投诉</p></div>
            </template>
            <el-table-column label="关联订单" min-width="150">
              <template #default="{ row }">
                <div class="mono-text">{{ row.orderNo || '—' }}</div>
                <div class="empty-text">{{ row.createdTime?.replace('T', ' ') }}</div>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="80">
              <template #default="{ row }">
                <StatusTag :type="row.type === 1 ? 'danger' : 'info'" size="small">{{ row.type === 1 ? '投诉' : '咨询' }}</StatusTag>
              </template>
            </el-table-column>
            <el-table-column label="客户" width="100">
              <template #default="{ row }">{{ row.username }}</template>
            </el-table-column>
            <el-table-column label="内容与回复" min-width="220">
              <template #default="{ row }">
                <div class="cp-content">{{ row.content }}</div>
                <div v-if="row.replyContent" class="cp-reply">回复：{{ row.replyContent }}</div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <StatusTag :type="row.status === 1 ? 'success' : 'warning'" size="small">
                  {{ row.status === 1 ? '已回复' : '待处理' }}
                </StatusTag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="95" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status === 0" size="small" type="primary" link @click="openReply(row)">回复</el-button>
                <span v-else class="empty-text">已处理</span>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination v-if="cpTotal > cpPageSize" class="pager" background layout="prev, pager, next, total"
                         :total="cpTotal" :page-size="cpPageSize" v-model:current-page="cpPageNum"
                         @current-change="loadComplaints" />
        </div>

        <!-- 售后处理 -->
        <div v-show="activeTab === 'aftersales'">
          <div class="page-header">
            <h1>售后管理</h1>
            <p>处理退款退货申请与售后状态</p>
          </div>
          <FilterBar>
            <el-radio-group v-model="asStatus" @change="loadAfterSales">
              <el-radio-button :value="''">全部</el-radio-button>
              <el-radio-button :value="0">待处理</el-radio-button>
              <el-radio-button :value="1">商家同意</el-radio-button>
              <el-radio-button :value="2">商家拒绝</el-radio-button>
              <el-radio-button :value="3">平台介入</el-radio-button>
              <el-radio-button :value="4">已完成</el-radio-button>
            </el-radio-group>
          </FilterBar>

          <div v-if="asError" class="state-error">
            <p>{{ asError }}</p>
            <el-button link type="primary" @click="loadAfterSales">重新加载</el-button>
          </div>
          <el-table v-else :data="afterSales" v-loading="asLoading">
            <template #empty>
              <div class="table-empty"><p>该状态下没有售后申请</p></div>
            </template>
            <el-table-column label="售后单" min-width="160">
              <template #default="{ row }">
                <div class="mono-text">{{ row.afterSaleNo }}</div>
                <div class="empty-text">{{ row.createdTime?.replace('T', ' ') }}</div>
              </template>
            </el-table-column>
            <el-table-column label="商品" min-width="140">
              <template #default="{ row }">
                <div class="prod-cell">
                  <FallbackImage :src="row.productImage" fit="cover" class="prod-img" />
                  <div>
                    <div>{{ row.productName }}</div>
                    <div class="empty-text">{{ row.skuName }} ×{{ row.quantity }}</div>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="85">
              <template #default="{ row }">
                <div>{{ asTypeText(row.type) }}</div>
                <div class="empty-text">¥{{ row.amount }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="reason" label="原因" min-width="70" show-overflow-tooltip />
            <el-table-column label="状态" width="105">
              <template #default="{ row }">
                <StatusTag :type="asStatusTag(row.status)" size="small">{{ asStatusText(row.status) }}</StatusTag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <template v-if="row.status === 0">
                  <el-button size="small" link type="primary" @click="agreeAfterSale(row)">同意</el-button>
                  <el-button size="small" link type="danger" @click="openReject(row)">拒绝</el-button>
                </template>
                <span v-else class="empty-text">—</span>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination v-if="asTotal > 0" class="pager" background layout="prev, pager, next, total"
                         :total="asTotal" :page-size="asPageSize" v-model:current-page="asPageNum"
                         @current-change="loadAfterSales" />
        </div>
    </el-card>

    <!-- 商品发布/编辑弹窗 -->
    <el-dialog v-model="productDialog" :title="editingId ? '编辑商品' : '发布商品'" width="780px" top="4vh">
      <el-form :model="productForm" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="商品名称" required>
              <el-input v-model="productForm.productName" maxlength="200" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分类">
              <el-cascader v-model="productForm.categoryId" :options="categoryOptions" :props="cascaderProps"
                           clearable placeholder="选择分类" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="卖点标题">
              <el-input v-model="productForm.productTitle" maxlength="300" placeholder="商品卖点/副标题（选填）" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品牌">
              <el-select v-model="productForm.brandId" clearable placeholder="选择品牌" style="width: 100%">
                <el-option v-for="b in brandOptions" :key="b.id" :value="b.id" :label="b.brandName" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="主图URL">
          <el-input v-model="productForm.mainImage" placeholder="https://..." />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="售价" required>
              <el-input-number v-model="productForm.price" :min="0.01" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="原价">
              <el-input-number v-model="productForm.originalPrice" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="总库存" required>
              <el-input-number v-model="productForm.stock" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="关键词/标签">
          <el-input v-model="productForm.keywords" placeholder="逗号分隔（选填）" />
          <el-input v-model="productForm.tags" placeholder="标签，逗号分隔（选填）" class="mt8" />
        </el-form-item>
        <el-form-item label="商品简介">
          <el-input v-model="productForm.brief" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>

        <!-- SKU -->
        <el-form-item label="规格SKU">
          <div class="line-box">
            <div v-for="(sku, i) in productForm.skus" :key="i" class="line-row">
              <el-input v-model="sku.skuName" placeholder="规格名（如 曜石黑/256G）" class="line-w1" />
              <el-input-number v-model="sku.price" :min="0" :precision="2" placeholder="价格" class="line-w2" />
              <el-input-number v-model="sku.stock" :min="0" placeholder="库存" class="line-w2" />
              <el-input v-model="sku.skuImage" placeholder="图片URL（选填）" class="line-w3" />
              <el-button type="danger" link @click="productForm.skus.splice(i, 1)">删除</el-button>
            </div>
            <el-button size="small" @click="productForm.skus.push({ skuName: '', price: null, stock: 0, skuImage: '' })">+ 添加规格</el-button>
          </div>
        </el-form-item>

        <!-- 参数 -->
        <el-form-item label="商品参数">
          <div class="line-box">
            <div v-for="(attr, i) in productForm.attrs" :key="i" class="line-row">
              <el-input v-model="attr.attrName" placeholder="参数名（如 屏幕）" class="line-w1" />
              <el-input v-model="attr.attrValue" placeholder="参数值（如 6.7英寸）" class="line-w3" />
              <el-button type="danger" link @click="productForm.attrs.splice(i, 1)">删除</el-button>
            </div>
            <el-button size="small" @click="productForm.attrs.push({ attrName: '', attrValue: '' })">+ 添加参数</el-button>
          </div>
        </el-form-item>

        <!-- 图片 -->
        <el-form-item label="轮播/详情图">
          <div class="line-box">
            <div v-for="(img, i) in productForm.images" :key="i" class="line-row">
              <el-input v-model="img.imageUrl" placeholder="图片URL" class="line-w3" />
              <el-select v-model="img.imageType" class="line-w2">
                <el-option :value="0" label="轮播图" />
                <el-option :value="1" label="详情图" />
              </el-select>
              <el-button type="danger" link @click="productForm.images.splice(i, 1)">删除</el-button>
            </div>
            <el-button size="small" @click="productForm.images.push({ imageUrl: '', imageType: 0 })">+ 添加图片</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="productDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingProduct" @click="saveProduct">保存</el-button>
      </template>
    </el-dialog>

    <!-- 售后拒绝弹窗 -->
    <el-dialog v-model="rejectDialog" title="拒绝售后" width="460px">
      <el-form label-width="90px">
        <el-form-item label="售后单号">{{ rejectRow?.afterSaleNo }}</el-form-item>
        <el-form-item label="拒绝原因" required>
          <el-input v-model="rejectReason" type="textarea" :rows="3" maxlength="200" show-word-limit
                    placeholder="请说明拒绝原因，用户可申请平台介入" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectDialog = false">取消</el-button>
        <el-button type="primary" :loading="rejecting" @click="doReject">确认拒绝</el-button>
      </template>
    </el-dialog>

    <!-- 回复咨询/投诉弹窗 -->
    <el-dialog v-model="replyDialog" title="回复客户" width="460px">
      <el-form label-width="72px">
        <el-form-item label="客户">{{ replyRow?.username }}</el-form-item>
        <el-form-item label="内容">
          <div class="cp-quote">{{ replyRow?.content }}</div>
        </el-form-item>
        <el-form-item label="回复" required>
          <el-input v-model="replyContent" type="textarea" :rows="4" maxlength="1000" show-word-limit
                    placeholder="请输入回复内容，提交后状态变为「已回复」" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialog = false">取消</el-button>
        <el-button type="primary" :loading="replyLoading" @click="submitReply">提交回复</el-button>
      </template>
    </el-dialog>

    <!-- 发货弹窗 -->
    <el-dialog v-model="deliverDialog" title="订单发货" width="460px">
      <el-form :model="deliverForm" label-width="90px">
        <el-form-item label="物流公司" required>
          <el-input v-model="deliverForm.companyName" placeholder="如 顺丰速运" />
        </el-form-item>
        <el-form-item label="物流单号" required>
          <el-input v-model="deliverForm.logisticsNo" placeholder="请输入物流单号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deliverDialog = false">取消</el-button>
        <el-button type="primary" :loading="delivering" @click="doDeliver">确认发货</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMyShop, updateMyShop, getMerchantProductPage, addMerchantProduct, updateMerchantProduct,
  updateProductStatus, getMerchantOrderPage, deliverOrder, getMerchantStats
} from '../api/merchant'
import { getCategoryTree, getBrandList, getProductDetail } from '../api/product'
import { getMerchantAfterSalePage, handleAfterSale } from '../api/afterSale'
import { getMerchantComplaintPage, replyComplaint } from '../api/complaint'

const route = useRoute()
const activeTab = ref(route.query.tab || 'shop')

// ===== 店铺 =====
const shop = ref(null)
const shopForm = ref({ shopName: '', shopLogo: '', shopBanner: '', shopIntro: '' })
const savingShop = ref(false)

async function loadShop() {
  shop.value = await getMyShop()
  shopForm.value = {
    shopName: shop.value.shopName || '',
    shopLogo: shop.value.shopLogo || '',
    shopBanner: shop.value.shopBanner || '',
    shopIntro: shop.value.shopIntro || ''
  }
}

async function saveShop() {
  savingShop.value = true
  try {
    await updateMyShop(shopForm.value)
    ElMessage.success('店铺信息已保存')
    loadShop()
  } catch (e) { /* 忽略 */ } finally {
    savingShop.value = false
  }
}

// ===== 商品 =====
const products = ref([])
const productTotal = ref(0)
const productPageNum = ref(1)
const productPageSize = 10
const productStatus = ref('')
const productLoading = ref(false)
const productError = ref('')
const productDialog = ref(false)
const editingId = ref(null)
const savingProduct = ref(false)
const categoryOptions = ref([])
const brandOptions = ref([])
const cascaderProps = { value: 'id', label: 'categoryName', children: 'children', checkStrictly: true, emitPath: false }
const productForm = ref(emptyProductForm())

const statusMap = { 0: '草稿', 1: '已上架', 2: '已下架' }
const statusText = (s) => statusMap[s] || '未知'

function emptyProductForm() {
  return {
    categoryId: null, brandId: null, productName: '', productTitle: '', mainImage: '',
    keywords: '', tags: '', brief: '', price: null, originalPrice: null, stock: 0,
    skus: [], attrs: [], images: []
  }
}

async function loadProducts() {
  productLoading.value = true
  productError.value = ''
  try {
    const data = await getMerchantProductPage({
      pageNum: productPageNum.value,
      pageSize: productPageSize,
      status: productStatus.value === '' ? undefined : productStatus.value
    })
    products.value = data.list || []
    productTotal.value = data.total || 0
  } catch (e) {
    // 错误提示由 request.js 拦截器统一弹出，这里避免「空表格 = 没数据」的误读
    products.value = []
    productTotal.value = 0
    productError.value = '商品列表没加载出来'
  } finally {
    productLoading.value = false
  }
}

async function openProductDialog(row) {
  productForm.value = emptyProductForm()
  if (row) {
    editingId.value = row.id
    const detail = await getProductDetail(row.id)
    productForm.value = {
      categoryId: detail.product.categoryId,
      brandId: detail.product.brandId,
      productName: detail.product.productName,
      productTitle: detail.product.productTitle || '',
      mainImage: detail.product.mainImage || '',
      keywords: detail.product.keywords || '',
      tags: detail.product.tags || '',
      brief: detail.product.brief || '',
      price: Number(detail.product.price),
      originalPrice: detail.product.originalPrice ? Number(detail.product.originalPrice) : null,
      stock: detail.product.stock,
      skus: (detail.skus || []).map(s => ({ skuName: s.skuName, price: Number(s.price), stock: s.stock, skuImage: s.skuImage || '' })),
      attrs: (detail.attrs || []).map(a => ({ attrName: a.attrName, attrValue: a.attrValue })),
      images: (detail.images || []).map(i => ({ imageUrl: i.imageUrl, imageType: i.imageType }))
    }
  } else {
    editingId.value = null
  }
  productDialog.value = true
}

async function saveProduct() {
  if (!productForm.value.productName || !productForm.value.price) {
    ElMessage.warning('请填写商品名称与售价')
    return
  }
  savingProduct.value = true
  try {
    if (editingId.value) {
      await updateMerchantProduct(editingId.value, productForm.value)
      ElMessage.success('商品已更新')
    } else {
      await addMerchantProduct(productForm.value)
      ElMessage.success('商品已发布（草稿），可上架展示')
    }
    productDialog.value = false
    loadProducts()
  } catch (e) { /* 忽略 */ } finally {
    savingProduct.value = false
  }
}

async function toggleStatus(row, status) {
  const action = status === 1 ? '上架' : '下架'
  try {
    await ElMessageBox.confirm(
      status === 1 ? `上架后商品会在商城展示，可随时下架。` : `下架后商城不再展示该商品，已下单的订单不受影响。`,
      `确定${action}「${row.productName}」吗？`,
      { type: 'warning', confirmButtonText: `确定${action}`, cancelButtonText: '再想想' }
    )
  } catch {
    return
  }
  await updateProductStatus(row.id, status)
  ElMessage.success(`已${action}`)
  loadProducts()
}

// ===== 订单 =====
const orders = ref([])
const orderTotal = ref(0)
const orderPageNum = ref(1)
const orderPageSize = 10
const orderStatus = ref('')
const orderLoading = ref(false)
const orderError = ref('')
const deliverDialog = ref(false)
const delivering = ref(false)
const deliverForm = ref({ orderId: null, companyName: '', logisticsNo: '' })

const orderStatusMap = { 0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '售后中' }
const orderStatusText = (s) => orderStatusMap[s] || '未知'

async function loadOrders() {
  orderLoading.value = true
  orderError.value = ''
  try {
    const data = await getMerchantOrderPage({
      pageNum: orderPageNum.value,
      pageSize: orderPageSize,
      status: orderStatus.value === '' ? undefined : orderStatus.value
    })
    orders.value = data.list || []
    orderTotal.value = data.total || 0
  } catch (e) {
    orders.value = []
    orderTotal.value = 0
    orderError.value = '订单列表没加载出来'
  } finally {
    orderLoading.value = false
  }
}

function openDeliver(row) {
  deliverForm.value = { orderId: row.id, companyName: '', logisticsNo: '' }
  deliverDialog.value = true
}

async function doDeliver() {
  if (!deliverForm.value.companyName || !deliverForm.value.logisticsNo) {
    ElMessage.warning('请填写物流公司与单号')
    return
  }
  delivering.value = true
  try {
    await deliverOrder(deliverForm.value.orderId, deliverForm.value.logisticsNo, deliverForm.value.companyName)
    ElMessage.success('发货成功，订单已进入待收货')
    deliverDialog.value = false
    loadOrders()
  } catch (e) { /* 忽略 */ } finally {
    delivering.value = false
  }
}

// ===== 统计 =====
const stats = ref({})
const statsLoading = ref(false)
const statsError = ref('')

async function loadStats() {
  statsLoading.value = true
  statsError.value = ''
  try {
    stats.value = await getMerchantStats()
  } catch (e) {
    stats.value = {}
    statsError.value = '经营数据没加载出来'
  } finally {
    statsLoading.value = false
  }
}

// ===== 售后处理 =====
const afterSales = ref([])
const asTotal = ref(0)
const asPageNum = ref(1)
const asPageSize = 10
const asStatus = ref('')
const asLoading = ref(false)
const asError = ref('')
const rejectDialog = ref(false)
const rejectReason = ref('')
const rejectRow = ref(null)
const rejecting = ref(false)
const asStatusMap = { 0: '待商家处理', 1: '商家同意', 2: '商家拒绝', 3: '平台介入', 4: '已完成', 5: '已撤销' }
const asTypeMap = { 0: '仅退款', 1: '退货退款', 2: '换货' }
const asStatusText = (s) => asStatusMap[s] || '未知'
const asTypeText = (t) => asTypeMap[t] || '售后'
const asStatusTag = (s) => (s === 0 ? 'warning' : s === 1 ? 'success' : s === 2 ? 'danger'
  : s === 3 ? 'primary' : s === 4 ? 'success' : 'info')

async function loadAfterSales() {
  asLoading.value = true
  asError.value = ''
  try {
    const data = await getMerchantAfterSalePage({
      pageNum: asPageNum.value,
      pageSize: asPageSize,
      status: asStatus.value === '' ? undefined : asStatus.value
    })
    afterSales.value = data.list || []
    asTotal.value = data.total || 0
  } catch (e) {
    afterSales.value = []
    asTotal.value = 0
    asError.value = '售后列表没加载出来'
  } finally {
    asLoading.value = false
  }
}

async function agreeAfterSale(row) {
  try {
    await ElMessageBox.confirm(
      `同意后立即退款 ¥${row.amount} 给买家，售后单结束且无法撤回。`,
      '同意售后并退款',
      { type: 'warning', confirmButtonText: '同意并退款', cancelButtonText: '再核对一下' }
    )
  } catch {
    return
  }
  await handleAfterSale(row.id, { agree: true })
  ElMessage.success('已同意，退款已原路退回')
  loadAfterSales()
}

function openReject(row) {
  rejectRow.value = row
  rejectReason.value = ''
  rejectDialog.value = true
}

async function doReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写拒绝原因')
    return
  }
  rejecting.value = true
  try {
    await handleAfterSale(rejectRow.value.id, { agree: false, rejectReason: rejectReason.value.trim() })
    ElMessage.success('已拒绝，买家可申请平台介入')
    rejectDialog.value = false
    loadAfterSales()
  } catch (e) { /* 忽略 */ } finally {
    rejecting.value = false
  }
}

// ===== 初始化 =====
async function loadMeta() {
  try {
    const cats = await getCategoryTree()
    categoryOptions.value = cats || []
    brandOptions.value = await getBrandList() || []
  } catch (e) { /* 忽略 */ }
}

// ===== 客户咨询/投诉 =====
const complaints = ref([])
const cpLoading = ref(false)
const cpError = ref('')
const cpStatus = ref('')
const cpTotal = ref(0)
const cpPageNum = ref(1)
const cpPageSize = 10
const replyDialog = ref(false)
const replyLoading = ref(false)
const replyRow = ref(null)
const replyContent = ref('')

async function loadComplaints() {
  cpLoading.value = true
  cpError.value = ''
  try {
    const data = await getMerchantComplaintPage({
      pageNum: cpPageNum.value,
      pageSize: cpPageSize,
      status: cpStatus.value === '' ? undefined : cpStatus.value
    })
    complaints.value = data.list || []
    cpTotal.value = data.total || 0
  } catch (e) {
    complaints.value = []
    cpTotal.value = 0
    cpError.value = '咨询列表没加载出来'
  } finally {
    cpLoading.value = false
  }
}

function openReply(row) {
  replyRow.value = row
  replyContent.value = ''
  replyDialog.value = true
}

async function submitReply() {
  const text = replyContent.value.trim()
  if (!text) {
    ElMessage.warning('请输入回复内容')
    return
  }
  replyLoading.value = true
  try {
    await replyComplaint(replyRow.value.id, text)
    ElMessage.success('已回复客户')
    replyDialog.value = false
    loadComplaints()
  } catch (e) { /* 错误已统一提示 */ } finally {
    replyLoading.value = false
  }
}

/** 侧边栏菜单切换：按 tab 加载对应区块数据，并把页码归到第 1 页 */
function onTabChange(tab) {
  productPageNum.value = 1
  orderPageNum.value = 1
  asPageNum.value = 1
  cpPageNum.value = 1
  const loaders = {
    shop: loadShop,
    products: loadProducts,
    orders: loadOrders,
    stats: loadStats,
    aftersales: loadAfterSales,
    complaints: loadComplaints
  }
  loaders[tab]?.()
}

// 侧边栏菜单（路由 query.tab）驱动内容切换
watch(() => route.query.tab, (tab) => {
  const next = tab || 'shop'
  if (next !== activeTab.value) {
    activeTab.value = next
    onTabChange(next)
  }
})

onMounted(() => {
  loadMeta()
  onTabChange(activeTab.value)
})
</script>

<style scoped>
.merchant-page { width: 100%; }
.page-header { margin-bottom: var(--space-5); }
.page-header h1 { margin: 0; color: var(--color-gray-950); font-size: var(--fs-title); line-height: var(--lh-title); font-weight: 600; }
.page-header p { margin: var(--space-2) 0 0; color: var(--color-gray-500); font-size: var(--fs-body); line-height: 1.5; }
.shop-img { width: 120px; height: 80px; border-radius: var(--radius-md); }
.empty-text { color: var(--color-gray-400); font-size: var(--fs-mini); }
.right { margin-left: auto; }
.prod-cell { display: flex; align-items: center; gap: var(--space-3); min-width: 0; }
.mono-text { font-family: Consolas, Menlo, monospace; font-size: var(--fs-mini); white-space: nowrap; }
.prod-img { width: 36px; height: 36px; flex: none; border-radius: var(--radius-md); }
.order-cell { display: flex; align-items: center; gap: var(--space-3); }
.order-img { width: 52px; height: 52px; flex: none; border-radius: var(--radius-md); }
.order-no { font-weight: 600; }
.order-time, .order-addr { margin-top: 2px; color: var(--color-gray-400); font-size: var(--fs-mini); }
.pager { margin-top: var(--space-4); justify-content: flex-end; }
.block { margin-top: var(--space-4); }
.mt8 { margin-top: var(--space-2); }
.line-box { width: 100%; }
.line-row { display: flex; align-items: center; flex-wrap: wrap; gap: var(--space-2); margin-bottom: var(--space-2); }
.line-w1 { width: 200px; }
.line-w2 { width: 130px; }
.line-w3 { flex: 1; min-width: 160px; }
.cp-content { color: var(--color-gray-700); font-size: var(--fs-body); white-space: pre-wrap; word-break: break-word; }
.cp-reply { margin-top: var(--space-1); color: var(--color-gray-600); font-size: var(--fs-mini); }
.cp-quote { width: 100%; padding: var(--space-2) var(--space-3); color: var(--color-gray-600); font-size: var(--fs-body); line-height: 1.6; white-space: pre-wrap; background: var(--color-gray-50); border-radius: var(--radius-md); box-sizing: border-box; }
.state-error { display: flex; flex-direction: column; align-items: center; gap: var(--space-2); padding: var(--space-8) 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.state-error p { margin: 0; }
.table-empty { padding: var(--space-6) 0; color: var(--color-gray-500); font-size: var(--fs-caption); }
.table-empty p { margin: 0 0 var(--space-2); }
.table-empty p:last-child { margin-bottom: 0; }
</style>
